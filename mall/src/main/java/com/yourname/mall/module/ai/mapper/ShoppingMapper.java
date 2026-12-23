package com.yourname.mall.module.ai.mapper;

import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface ShoppingMapper {
    record ProductRow(long id, String name, BigDecimal minPrice, long totalStock, String variants) {}

    @Select("""
        SELECT p.id, p.name, MIN(s.price) AS min_price, SUM(s.stock) AS total_stock,
               JSON_ARRAYAGG(JSON_OBJECT('skuId',s.id,'skuName',s.sku_name,'attrs',s.attrs,
                                        'price',s.price,'stock',s.stock)) AS variants
        FROM product_spu p
        JOIN product_sku s ON p.id=s.spu_id JOIN category c ON p.category_id=c.id
        WHERE p.status=1 AND p.deleted=0 AND c.deleted=0 AND s.deleted=0 AND s.stock>0
          AND s.price BETWEEN #{minPrice} AND #{maxPrice}
        AND (c.name=#{term} OR LOCATE(#{term}, CONCAT_WS(' ',p.name,p.subtitle,s.sku_name,s.attrs))>0)
        GROUP BY p.id,p.name,p.sales ORDER BY p.sales DESC,p.id LIMIT 5
        """)
    List<ProductRow> search(@Param("minPrice") BigDecimal minPrice, @Param("maxPrice") BigDecimal maxPrice,
                            @Param("term") String term);
}
