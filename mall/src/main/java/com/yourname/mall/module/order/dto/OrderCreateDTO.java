package com.yourname.mall.module.order.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.math.BigDecimal;

/**
 * 下单请求。
 *
 * 两种模式：
 * - 传 cartIds：从购物车勾选的条目下单
 * - 传 skuId + quantity：立即购买
 */
@Data
public class OrderCreateDTO {

    /** 收货地址 id */
    private Long addressId;

    /** 购物车条目 id，逗号分隔；与 skuId 二选一 */
    private String cartIds;

    /** 立即购买：SKU id */
    private Long skuId;

    /** 立即购买：数量 */
    private Integer quantity;

    private String remark;
    private Long couponId;
    private Long points;
    /** 仅用于检测报价变化，不参与计价。 */
    private BigDecimal expectedPayAmount;

    /** 幂等 token（前端生成 UUID），防止重复提交 */
    @NotBlank(message = "缺少幂等标识")
    private String idempotentToken;
}
