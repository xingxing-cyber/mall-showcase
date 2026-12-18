package com.yourname.mall.module.product.vo;

import lombok.Data;

import java.math.BigDecimal;

/** 商品列表项（不含详情和 SKU，尽量轻） */
@Data
public class ProductListVO {

    private Long id;

    private Long categoryId;

    private String name;

    private String subtitle;

    private String mainImage;

    private BigDecimal price;

    private Integer sales;
}
