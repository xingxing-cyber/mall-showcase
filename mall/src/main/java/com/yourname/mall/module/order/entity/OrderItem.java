package com.yourname.mall.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单明细。
 *
 * ★ 快照原则：productName / productImage / skuName / price 都是下单时复制的一份，
 * 绝不关联商品表实时查。否则商家改名、改价、下架，历史订单就变了。
 */
@Data
@TableName("order_item")
public class OrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField(exist = false)
    private boolean reviewed;

    private Long orderId;

    private String orderNo;

    private Long spuId;

    private Long skuId;

    /** 商品名快照 */
    private String productName;

    /** 商品图快照 */
    private String productImage;

    /** 规格名快照 */
    private String skuName;

    /** 成交单价快照 */
    private BigDecimal price;

    private Integer quantity;

    private BigDecimal totalPrice;

    private LocalDateTime createTime;
}
