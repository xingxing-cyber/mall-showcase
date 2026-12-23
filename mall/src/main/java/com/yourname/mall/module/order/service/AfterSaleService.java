package com.yourname.mall.module.order.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.benefit.service.BenefitService;
import com.yourname.mall.module.flash.service.FlashQuota;
import com.yourname.mall.module.message.service.OrderMessages;
import com.yourname.mall.module.order.entity.Order;
import com.yourname.mall.module.order.enums.OrderStatus;
import com.yourname.mall.module.order.mapper.AfterSaleMapper;
import com.yourname.mall.module.order.mapper.OrderMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AfterSaleService {
    private final FlashQuota flashQuota;
    private final BenefitService benefits;
    private final AfterSaleMapper mapper;
    private final OperationLog logs;
    private final OrderMessages messages;
    private final OrderMapper orders;

    public Map<String,Object> details(String no) {
        var shipments = mapper.shipments(no);
        var refunds = mapper.refunds(no);
        return Map.of("shipments", shipments,"refunds", refunds,"benefits", benefits.snapshot(no));
    }

    public boolean eligible(Order order) {
        OrderStatus status = OrderStatus.of(order.getStatus());
        return status != null && status.canTransitTo(OrderStatus.AFTER_SALE) &&
                (status != OrderStatus.COMPLETED || (order.getReceiveTime()!=null &&
                        order.getReceiveTime().plusDays(7).isAfter(LocalDateTime.now())));
    }

    private Order lock(String no) {
        var order = orders.selectOne(Wrappers.<Order>lambdaQuery().eq(Order::getOrderNo,no).last("FOR UPDATE"));
        if (order == null) throw BusinessException.of(ResultCode.ORDER_NOT_FOUND,"订单不存在");
        return order;
    }

    private void check(boolean ok, String message) {
        if (!ok) throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL,message);
    }

    @Transactional
    public void apply(long user, String no, String reason) {
        var order = lock(no);
        if (order.getUserId()!=user) throw BusinessException.of(ResultCode.FORBIDDEN,"无权操作该订单");
        check(eligible(order),"当前订单不可申请退款或已超过收货后 7 天");
        check(orders.transitStatus(order.getId(),order.getStatus(),OrderStatus.AFTER_SALE.getCode()) == 1,"订单状态已变化");
        mapper.request(no, order.getStatus(), order.getPayAmount(), reason.strip());
    }

    @Transactional
    public void decide(long admin, String no, long requestId, boolean approve, boolean returned, String reply) {
        var order = lock(no);
        check(order.getStatus()==OrderStatus.AFTER_SALE.getCode(), "此订单当前不在售后中");
        // 必须指向具体的申请，避免旧审核页误批买家再次提交的新申请。
        var prior = mapper.lockPending(no, requestId);
        check(prior.size()==1,"申请已处理，请刷新后重试");
        OrderStatus before = OrderStatus.of(prior.get(0));
        OrderStatus target = approve ? OrderStatus.REFUNDED : before;
        check(OrderStatus.AFTER_SALE.canTransitTo(target),"订单状态异常");
        if (approve) {
            check(before==OrderStatus.PENDING_SHIP || returned,"发货后须先确认退货已入库");
            reversePayment(order);
            flashQuota.releaseOrder(no);
            benefits.reverse(order);
        } else {
            check(reply!=null && !reply.isBlank(),"请填写拒绝原因");
        }
        check(orders.transitStatus(order.getId(),order.getStatus(),target.getCode())==1,"订单已变更");
        mapper.decide(approve ? 1 : 2, reply, admin, requestId);
        String result = approve ? "已完成模拟退款 ¥"+order.getPayAmount() : "申请未通过，订单已恢复原状态";
        messages.send(Long.toString(requestId),order.getUserId(),no,"refund",approve?"退款申请已通过":"退款申请未通过",
                result+(reply==null || reply.isBlank()?"":"。商家回复："+reply.strip()));
        logs.record("售后",approve?"同意退款":"拒绝退款","订单 "+no+" · 申请 #"+requestId);
    }

    private void reversePayment(Order order) {
        String no = order.getOrderNo();
        check(mapper.reversePayment(no, order.getPayAmount())==1,"模拟支付流水异常，未退款");
        mapper.reverseSales(no);
        // 库存归还到原 SKU；逻辑删除的规格也保留账目，但不能重新上架。
        int count = mapper.skuCount(no);
        int restored = mapper.restoreStock(no);
        check(count>0 && restored==count && mapper.reverseStockRecords(no)==count,
                "库存流水不完整，未退款");
        mapper.markClosed(order.getId());
    }
}
