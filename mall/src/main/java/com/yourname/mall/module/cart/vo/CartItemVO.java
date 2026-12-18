package com.yourname.mall.module.cart.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

@Data
public class CartItemVO {

    private Long id;

    private Long spuId;

    private Long skuId;

    private Integer quantity;

    private Integer checked;

    /** 以下为关联查询出的商品信息（列表展示用） */
    private String productName;

    private String productImage;

    private String skuName;

    private Map<String, String> attrs;

    private BigDecimal price;

    /** 当前库存，前端据此提示"库存不足" */
    private Integer stock;

    /** 小计 = price * quantity */
    private BigDecimal subtotal;
}
