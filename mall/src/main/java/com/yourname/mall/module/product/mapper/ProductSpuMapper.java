package com.yourname.mall.module.product.mapper;

import com.yourname.mall.module.product.entity.ProductSpu;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Mapper
public interface ProductSpuMapper extends BaseMapper<ProductSpu> {
    record Live(long version,int status,int sales,BigDecimal price,Long skuId,BigDecimal skuPrice,Integer stock) {}

    // 不从缓存复用价格、库存、销量或上下架状态。一次查询读取同一快照下的全部动态字段。
    @Select("""
        SELECT p.content_version AS version,p.status,p.sales,p.price,s.id AS sku_id,s.price AS sku_price,s.stock
        FROM product_spu p LEFT JOIN product_sku s ON s.spu_id=p.id AND s.deleted=0
        WHERE p.id=#{id} AND p.deleted=0 ORDER BY s.id
        """)
    List<Live> live(long id);

    default Page<ProductSpu> available(Page<ProductSpu> page, Long categoryId, String keyword, String sortBy, String kind, String feature) {
        LambdaQueryWrapper<ProductSpu> qw = Wrappers.<ProductSpu>lambdaQuery()
                .eq(ProductSpu::getStatus, 1);

        if (categoryId != null) {
            qw.and(w -> w.eq(ProductSpu::getCategoryId, categoryId)
                    .or().apply("category_id IN (SELECT id FROM category WHERE parent_id={0} AND deleted=0)", categoryId));
        }
        // 两个条件必须命中同一规格。使用 EXISTS 避免同一商品的多个 SKU 影响总数和分页。
        boolean byKind = StringUtils.hasText(kind), byFeature = StringUtils.hasText(feature);
        if (byKind || byFeature) {
            String sql = "EXISTS (SELECT 1 FROM product_sku v WHERE v.spu_id=product_spu.id AND v.deleted=0";
            var args = new ArrayList<String>();
            if (byKind) {
                sql += " AND v.attrs->>'$.\"类型\"'={0}";
                args.add(kind.trim());
            }
            if (byFeature) {
                sql += " AND v.attrs->>'$.\"主打功能\"'={" + args.size() + "}";
                args.add(feature.trim());
            }
            qw.apply(sql + ")", args.toArray());
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            qw.and(w -> w.like(ProductSpu::getName, kw)
                    .or().like(ProductSpu::getSubtitle, kw)
                    .or().apply("""
                        EXISTS (SELECT 1 FROM product_sku v WHERE v.spu_id=product_spu.id AND v.deleted=0
                            AND (v.attrs->>'$."类型"'={0} OR v.attrs->>'$."主打功能"'={0}))
                        """, kw));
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
