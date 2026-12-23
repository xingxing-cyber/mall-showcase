package com.yourname.mall.module.product.vo;

import lombok.Data;

import java.util.List;

@Data
public class CategoryVO {

    private Long id;

    private Long parentId;

    private String name;

    private Integer level;

    private Integer sort;

    private String icon;

    /** 子分类（两级分类，二级没有 children） */
    private List<CategoryVO> children;

    public record Filter(String kind, String feature) {}
    private List<Filter> filters;
}
