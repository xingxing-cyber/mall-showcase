package com.yourname.mall.module.product.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class ProductDetailVO {

    private Long id;

    private Long categoryId;

    private String name;

    private String subtitle;

    private String mainImage;

    private List<String> images;

    private String detail;

    private BigDecimal price;

    private Integer sales;

    /** ★ 详情页必须带全部 SKU，前端据此做规格选择 */
    private List<SkuVO> skus;

    @Data
    public static class SkuVO {
        private Long id;
        private String skuName;
        private Map<String, String> attrs;
        private BigDecimal price;
        private Integer stock;
        private String image;
    }
}
