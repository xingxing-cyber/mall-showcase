package com.yourname.mall.module.order.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class OrderVO {

    private Long id;

    private String orderNo;

    private BigDecimal totalAmount;

    private BigDecimal freight;

    private BigDecimal payAmount;

    private Integer status;

    private String statusDesc;

    private String receiverInfo;

    private String remark;
    private java.util.Map<String,Object> fulfillment;
    private boolean refundable;

    private LocalDateTime payTime;

    private LocalDateTime shipTime;

    private LocalDateTime receiveTime;

    private LocalDateTime createTime;

    /**
     * ★ 支付截止时间（下单时间 + 超时时长）。
     * 仅待支付订单有值，前端据此显示倒计时。
     */
    private LocalDateTime expireTime;

    /** ★ 剩余支付秒数，前端可直接用于倒计时，避免客户端时钟不准 */
    private Long remainSeconds;

    private List<OrderItemVO> items;

    @Data
    public static class OrderItemVO {
        private Long id;
        private Long spuId;
        private Long skuId;
        private boolean reviewed;
        private String productName;
        private String productImage;
        private String skuName;
        private BigDecimal price;
        private Integer quantity;
        private BigDecimal totalPrice;
    }
}
