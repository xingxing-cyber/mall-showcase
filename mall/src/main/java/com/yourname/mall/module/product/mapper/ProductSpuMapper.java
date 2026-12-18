package com.yourname.mall.module.product.mapper;

import com.yourname.mall.module.product.entity.ProductSpu;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.util.StringUtils;

@Mapper
public interface ProductSpuMapper extends BaseMapper<ProductSpu> {
    default Page<ProductSpu> available(Page<ProductSpu> page, Long categoryId, String keyword, String sortBy) {
        LambdaQueryWrapper<ProductSpu> qw = Wrappers.<ProductSpu>lambdaQuery()
                .eq(ProductSpu::getStatus, 1);

        if (categoryId != null) {
            qw.and(w -> w.eq(ProductSpu::getCategoryId, categoryId)
                    .or().apply("category_id IN (SELECT id FROM category WHERE parent_id={0} AND deleted=0)", categoryId));
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            qw.and(w -> w.like(ProductSpu::getName, kw)
                    .or().like(ProductSpu::getSubtitle, kw));
        }

        // ★ 排序白名单
        switch (sortBy == null ? "" : sortBy) {
            case "price_asc" -> qw.orderByAsc(ProductSpu::getPrice);
            case "price_desc" -> qw.orderByDesc(ProductSpu::getPrice);
            case "sales" -> qw.orderByDesc(ProductSpu::getSales);
            default -> qw.orderByDesc(ProductSpu::getId);
        }

        return selectPage(page, qw);
    }
}
