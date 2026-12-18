package com.yourname.mall.module.product.vo;

import java.util.List;

/** 商城商品分页契约；与只返回 records、total 的后台分页不同。 */
public record ProductPageVO(List<ProductListVO> records, long total, long size, long current, long pages) {}
