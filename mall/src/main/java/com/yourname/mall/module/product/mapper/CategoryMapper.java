package com.yourname.mall.module.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yourname.mall.module.product.entity.Category;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
    record Facet(long categoryId, String kind, String feature) {}

    // 只取实际在售的类型/功能组合，避免为每个分类单独查询或按当前页推断筛选项。
    @Select("""
        SELECT DISTINCT p.category_id, s.attrs->>'$."类型"' AS kind, s.attrs->>'$."主打功能"' AS feature
        FROM product_spu p JOIN product_sku s ON s.spu_id=p.id
        WHERE p.deleted=0 AND p.status=1 AND s.deleted=0
        ORDER BY p.category_id,kind,feature
        """)
    List<Facet> facets();
}
