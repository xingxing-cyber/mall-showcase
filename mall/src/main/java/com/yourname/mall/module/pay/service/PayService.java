package com.yourname.mall.module.pay.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.order.entity.Order;
import com.yourname.mall.module.order.entity.StockRecord;
import com.yourname.mall.module.order.enums.OrderStatus;
import com.yourname.mall.module.order.mapper.OrderMapper;
import com.yourname.mall.module.order.mapper.StockRecordMapper;
import com.yourname.mall.module.pay.dto.PayCallbackDTO;
import com.yourname.mall.module.pay.dto.PayRequestDTO;
import com.yourname.mall.module.pay.entity.Payment;
import com.yourname.mall.module.pay.mapper.PaymentMapper;
import com.yourname.mall.module.pay.mapper.PaymentSalesMapper;
import com.yourname.mall.module.pay.vo.PayVO;

import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PayService {
    private final PaymentSalesMapper sales;

    private final PaymentMapper paymentMapper;
    private final OrderMapper orderMapper;
    private final StockRecordMapper stockRecordMapper;

    /** 模拟支付的签名密钥，生产从配置读 */
    @Value("${mall.pay.secret:mall-mock-pay-secret}")
    private String paySecret;

    private void checkDeadline(Order order) {
        if (order.getExpireTime()!=null && !LocalDateTime.now().isBefore(order.getExpireTime())) {
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL,"订单已超过支付时限");
        }
    }

    /**
     * 发起支付。
     *
     * 生成一条 payment 记录（状态待支付），返回模拟的签名。
     * 真实场景这里会调第三方下单接口并返回支付链接/二维码。
     */
    @Transactional(rollbackFor = Exception.class)
    public PayVO create(Long userId, PayRequestDTO dto) {
        Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                .eq(Order::getOrderNo, dto.getOrderNo()).last("FOR UPDATE"));
        if (order == null) {
            throw BusinessException.of(ResultCode.ORDER_NOT_FOUND, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw BusinessException.of(ResultCode.FORBIDDEN, "无权支付该订单");
        }

        OrderStatus status = OrderStatus.of(order.getStatus());
        if (status == OrderStatus.PENDING_SHIP) {
            throw BusinessException.of(ResultCode.ORDER_ALREADY_PAID, "订单已支付，请勿重复支付");
        }
        if (status != OrderStatus.PENDING_PAY) {
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL,
                    "当前状态【" + (status == null ? "未知" : status.getDesc()) + "】不可支付");
        }

        checkDeadline(order);

        // 复用未完成的支付单，避免重复创建
        Payment exist = paymentMapper.selectOne(Wrappers.<Payment>lambdaQuery()
                .eq(Payment::getOrderNo, dto.getOrderNo())
                .eq(Payment::getStatus, Payment.STATUS_PENDING)
                .orderByDesc(Payment::getId)
                .last("LIMIT 1"));

        Payment payment = exist;
        if (payment == null) {
            payment = new Payment();
            payment.setOrderId(order.getId());
            payment.setOrderNo(order.getOrderNo());
            payment.setPayNo("PAY" + IdUtil.getSnowflakeNextIdStr());
            payment.setAmount(order.getPayAmount());
            payment.setPayType(dto.getPayType() == null ? Payment.TYPE_MOCK : dto.getPayType());
            payment.setStatus(Payment.STATUS_PENDING);
            paymentMapper.insert(payment);
        }

        PayVO vo = new PayVO();
        vo.setOrderNo(payment.getOrderNo());
        vo.setPayNo(payment.getPayNo());
        vo.setAmount(payment.getAmount());
        vo.setStatus(payment.getStatus());
        vo.setStatusDesc("待支付");
        vo.setSign(sign(payment.getPayNo(), payment.getOrderNo(), payment.getAmount()));
        // 模拟支付：前端拿到这个 sign 直接调回调接口即可视为"支付成功"
        vo.setPayUrl("/api/pay/callback");
        return vo;
    }

    /**
     * 支付回调 —— 真实支付场景的核心。
     *
     * 三件事必须做好：
     * 1. ★ 验签：防止伪造回调（别人构造请求把订单改成已支付）
     * 2. ★ 幂等：同一 payNo 重复回调只处理一次
     * 3. ★ 主动查询：处理完再查一次订单状态，防止回调丢失
     */
    @Transactional(rollbackFor = Exception.class)
    public void callback(PayCallbackDTO dto) {
        // ---------- 1. 验签 ----------
        String expect = sign(dto.getPayNo(), dto.getOrderNo(), dto.getAmount());
        if (!expect.equalsIgnoreCase(dto.getSign())) {
            log.warn("支付回调验签失败 payNo={}", dto.getPayNo());
            throw BusinessException.of(ResultCode.PAY_CALLBACK_INVALID, "签名校验失败，非法回调");
        }

        // ---------- 2. 查支付单 ----------
        Payment payment = paymentMapper.selectOne(Wrappers.<Payment>lambdaQuery()
                .eq(Payment::getPayNo, dto.getPayNo()));
        if (payment == null || !payment.getOrderNo().equals(dto.getOrderNo())) {
            throw BusinessException.of(ResultCode.PAY_FAILED, "支付单不存在");
        }

        // ★ 幂等：已经成功过就直接返回，不重复处理
        if (payment.getStatus() == Payment.STATUS_SUCCESS) {
            log.info("重复回调，已忽略 payNo={}", dto.getPayNo());
            return;
        }

        // ---------- 3. 校验金额，防止篡改 ----------
        if (payment.getAmount().compareTo(dto.getAmount()) != 0) {
            log.warn("支付金额不一致 payNo={} 应付={} 实付={}",
                    dto.getPayNo(), payment.getAmount(), dto.getAmount());
            throw BusinessException.of(ResultCode.PAY_FAILED, "支付金额不一致");
        }

        // ---------- 4. 更新支付单（带条件，防止并发重复处理）----------
        int payUpdated = paymentMapper.update(null, Wrappers.<Payment>lambdaUpdate()
                .eq(Payment::getId, payment.getId())
                .eq(Payment::getStatus, Payment.STATUS_PENDING)
                .set(Payment::getStatus, Payment.STATUS_SUCCESS)
                .set(Payment::getCallbackTime, LocalDateTime.now()));
        if (payUpdated == 0) {
            // 并发：别的线程已经处理了
            log.info("并发回调，支付单已被处理 payNo={}", dto.getPayNo());
            return;
        }

        // ---------- 5. 订单状态流转：待支付 → 待发货 ----------
        Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                .eq(Order::getOrderNo, payment.getOrderNo()));
        if (order == null) {
            throw BusinessException.of(ResultCode.ORDER_NOT_FOUND, "订单不存在");
        }

        checkDeadline(order);
        int orderUpdated = orderMapper.transitStatus(order.getId(),
                OrderStatus.PENDING_PAY.getCode(), OrderStatus.PENDING_SHIP.getCode());
        if (orderUpdated == 0) {
            log.warn("订单状态流转失败，可能已被取消 orderNo={}", order.getOrderNo());
            throw BusinessException.of(ResultCode.ORDER_STATUS_ILLEGAL,
                    "订单状态异常，无法完成支付");
        }
        orderMapper.update(null, Wrappers.<Order>lambdaUpdate()
                .eq(Order::getId, order.getId())
                .set(Order::getPayTime, LocalDateTime.now()));

        // ---------- 6. 库存流水：占用中 → 已消耗 ----------
        consumeStock(order.getOrderNo());

        // ---------- 7. ★ 主动查询：确认订单确实已是待发货 ----------
        // 真实场景回调可能丢失，这里主动核实，发现问题立即告警
        Order verify = orderMapper.selectById(order.getId());
        if (verify == null || verify.getStatus() != OrderStatus.PENDING_SHIP.getCode()) {
            log.error("支付回调后订单状态校验异常 orderNo={} status={}",
                    order.getOrderNo(), verify == null ? "null" : verify.getStatus());
        } else {
            log.info("支付成功 orderNo={} payNo={} amount={}",
                    order.getOrderNo(), payment.getPayNo(), payment.getAmount());
        }
    }

    /**
     * 消耗库存流水：占用中 → 已消耗。
     *
     * 支付成功后库存就是真的卖掉了，
     * 这些流水不能再被取消订单的逻辑释放回库存。
     */
    private void consumeStock(String orderNo) {
        sales.incrementSales(orderNo);
        List<StockRecord> records = stockRecordMapper.selectList(
                Wrappers.<StockRecord>lambdaQuery()
                        .eq(StockRecord::getOrderNo, orderNo)
                        .eq(StockRecord::getStatus, StockRecord.STATUS_OCCUPIED));
        for (StockRecord r : records) {
            stockRecordMapper.update(null, Wrappers.<StockRecord>lambdaUpdate()
                    .eq(StockRecord::getId, r.getId())
                    .eq(StockRecord::getStatus, StockRecord.STATUS_OCCUPIED)
                    .set(StockRecord::getStatus, StockRecord.STATUS_CONSUMED));
        }
    }

    /** 查询支付状态 */
    public PayVO queryStatus(Long userId, String orderNo) {
        Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                .eq(Order::getOrderNo, orderNo));
        if (order == null) {
            throw BusinessException.of(ResultCode.ORDER_NOT_FOUND, "订单不存在");
        }
        if (!order.getUserId().equals(userId)) {
            throw BusinessException.of(ResultCode.FORBIDDEN, "无权查看该订单");
        }

        Payment payment = paymentMapper.selectOne(Wrappers.<Payment>lambdaQuery()
                .eq(Payment::getOrderNo, orderNo)
                .orderByDesc(Payment::getId)
                .last("LIMIT 1"));

        PayVO vo = new PayVO();
        vo.setOrderNo(orderNo);
        if (payment != null) {
            vo.setPayNo(payment.getPayNo());
            vo.setAmount(payment.getAmount());
            vo.setStatus(payment.getStatus());
            vo.setStatusDesc(switch (payment.getStatus()) {
                case Payment.STATUS_SUCCESS -> "支付成功";
                case Payment.STATUS_REFUNDED -> "已退款";
                case Payment.STATUS_FAILED -> "支付失败";
                default -> "待支付";
            });
        }
        return vo;
    }

    /**
     * 生成签名。
     *
     * 真实场景用平台提供的私钥做 HMAC/RSA 签名，
     * 这里用 MD5(secret + payNo + orderNo + amount) 模拟，
     * 重点是**流程要走通**：有签名、会校验、校验失败要拒绝。
     */
    private String sign(String payNo, String orderNo, BigDecimal amount) {
        String raw = paySecret + payNo + orderNo + amount.stripTrailingZeros().toPlainString();
        return DigestUtil.md5Hex(raw);
    }
}
