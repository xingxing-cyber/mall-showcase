package com.yourname.mall.module.order.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.message.service.OrderMessages;
import com.yourname.mall.module.order.entity.Order;
import com.yourname.mall.module.order.enums.OrderStatus;
import com.yourname.mall.module.order.mapper.AdminOrderMapper;
import com.yourname.mall.module.order.mapper.OrderMapper;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.constraints.*;
import com.yourname.mall.module.demo.service.DemoScope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 后台订单管理。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminOrderService {

    private final OrderMapper orderMapper;
    private final DemoScope scope;
    private final AdminOrderMapper mapper;
    private final OperationLog logs;
    private final OrderMessages messages;

    public record Filters(@Min(0) @Max(6) Integer status, @Size(max=64) String keyword,
                          LocalDate startDate, LocalDate endDate,
                          @PositiveOrZero @Digits(integer=8,fraction=2) BigDecimal minAmount,
                          @PositiveOrZero @Digits(integer=8,fraction=2) BigDecimal maxAmount) {}

    public PageResult<Map<String,Object>> orders(Filters filters, int pageNo) {
        return PageResult.of(query(filters,PageResult.request(pageNo),false));
    }

    public List<Map<String,Object>> export(Filters filters) {
        var rows = PageResult.export(query(filters,PageResult.exportRequest(),true));
        rows.forEach(row -> row.put("statusName",OrderStatus.of(((Number)row.get("status")).intValue()).getDesc()));
        return rows;
    }

    private Page<Map<String,Object>> query(Filters f, Page<?> page, boolean export) {
        if (f.startDate()!=null && f.endDate()!=null && f.startDate().isAfter(f.endDate()))
            throw BusinessException.of(ResultCode.PARAM_ERROR,"开始日期不能晚于结束日期");
        if (f.minAmount()!=null && f.maxAmount()!=null && f.minAmount().compareTo(f.maxAmount())>0)
            throw BusinessException.of(ResultCode.PARAM_ERROR,"最低金额不能高于最高金额");
        String term = f.keyword()==null || f.keyword().isBlank() ? null : "%"+f.keyword().strip()+"%";
        return mapper.orders(page,export,f.status(),term,f.startDate(),
                f.endDate()==null ? null : f.endDate().plusDays(1),f.minAmount(),f.maxAmount(),scope.buyer());
    }

    /** 导航角标与物流、售后的待处理队列口径一致，只返回数量。 */
    public Map<String,Object> pendingCounts() {
        return mapper.pendingCounts();
    }

    @Transactional(readOnly=true)
    public PageResult<Map<String,Object>> shipments(String keyword, int state, int pageNo) {
        if (state < -1 || state > 1) throw BusinessException.of(ResultCode.PARAM_ERROR,"未知发货状态");
        return PageResult.of(mapper.shipments(PageResult.request(pageNo),"%"+keyword.strip()+"%",state,scope.buyer()));
    }

    @Transactional(readOnly=true)
    public PageResult<Map<String,Object>> refunds(String keyword, int state, int pageNo) {
        if (state < -1 || state > 2) throw BusinessException.of(ResultCode.PARAM_ERROR,"未知审核状态");
        return PageResult.of(mapper.refunds(PageResult.request(pageNo),"%"+keyword.strip()+"%",state,scope.buyer()));
    }

    /**
     * 发货：待发货 → 待收货。
     *
     * 用乐观流转（WHERE status=?）保证并发安全，
     * 和用户端取消订单用的是同一套机制。
     */
    @Transactional(rollbackFor = Exception.class)
    public void ship(String orderNo, String carrier, String tracking) {
        Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                .eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw BusinessException.of(ResultCode.ORDER_NOT_FOUND, "订单不存在");
        }

        OrderStatus current = OrderStatus.of(order.getStatus());
        if (current != OrderStatus.PENDING_SHIP) {
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL,
                    "当前状态【" + (current == null ? "未知" : current.getDesc()) + "】不可发货");
        }
        if (!current.canTransitTo(OrderStatus.PENDING_RECEIVE)) {
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL, "状态流转非法");
        }

        int affected = orderMapper.transitStatus(order.getId(),
                OrderStatus.PENDING_SHIP.getCode(), OrderStatus.PENDING_RECEIVE.getCode());
        if (affected == 0) {
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL, "订单状态已变化，请刷新后重试");
        }

        orderMapper.update(null, Wrappers.<Order>lambdaUpdate()
                .eq(Order::getId, order.getId())
                .set(Order::getShipTime, LocalDateTime.now()));

        mapper.ship(orderNo, carrier.strip(), tracking.strip());
        messages.send(orderNo,order.getUserId(),orderNo,"shipment","订单已发货",carrier.strip()+" · 运单号："+tracking.strip());
        logs.record("物流","确认发货","订单 "+orderNo);
        log.info("订单已发货 orderNo={}", orderNo);
    }
}
