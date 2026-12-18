package com.yourname.mall.module.order.enums;

import lombok.Getter;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 订单状态机。
 *
 * ★ 设计要点：把所有合法流转集中声明在静态表里，
 * service 里只调 canTransitTo() 校验，不散落 if-else。
 * 面试讲到"状态机设计"时，这是最直接的证据。
 */
@Getter
public enum OrderStatus {

    PENDING_PAY(0, "待支付"),
    PENDING_SHIP(1, "待发货"),
    PENDING_RECEIVE(2, "待收货"),
    COMPLETED(3, "已完成"),
    CANCELLED(4, "已取消"),
    REFUNDED(5, "已退款"),
    AFTER_SALE(6, "售后中");

    private final int code;
    private final String desc;

    OrderStatus(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /** 合法流转表：当前状态 → 允许到达的状态集合 */
    private static final Map<OrderStatus, Set<OrderStatus>> TRANSITIONS = new EnumMap<>(OrderStatus.class);

    static {
        // 待支付 → 待发货（支付成功） / 已取消（用户取消、超时）
        TRANSITIONS.put(PENDING_PAY, EnumSet.of(PENDING_SHIP, CANCELLED));
        // 待发货 → 待收货（发货） / 申请售后
        TRANSITIONS.put(PENDING_SHIP, EnumSet.of(PENDING_RECEIVE, AFTER_SALE));
        // 待收货 → 已完成（确认收货） / 申请售后
        TRANSITIONS.put(PENDING_RECEIVE, EnumSet.of(COMPLETED, AFTER_SALE));
        // 已完成 → 售后中（售后期内申请）
        TRANSITIONS.put(COMPLETED, EnumSet.of(AFTER_SALE));
        // 终态：不可再流转
        TRANSITIONS.put(CANCELLED, Collections.emptySet());
        TRANSITIONS.put(REFUNDED, Collections.emptySet());
        TRANSITIONS.put(AFTER_SALE, EnumSet.of(PENDING_SHIP, PENDING_RECEIVE, COMPLETED, REFUNDED));
    }

    public static OrderStatus of(Integer code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(s -> s.code == code)
                .findFirst()
                .orElse(null);
    }

    /**
     * ★ 状态流转校验。非法流转直接返回 false，由调用方抛业务异常。
     */
    public boolean canTransitTo(OrderStatus target) {
        if (target == null) {
            return false;
        }
        return TRANSITIONS.getOrDefault(this, Collections.emptySet()).contains(target);
    }

    public boolean isFinal() {
        return TRANSITIONS.getOrDefault(this, Collections.emptySet()).isEmpty();
    }
}
