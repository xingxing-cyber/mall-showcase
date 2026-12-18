package com.yourname.mall.module.agent.mapper;

import org.apache.ibatis.annotations.*;
import java.util.List;
import java.math.BigDecimal;

@Mapper
public interface AgentProductMapper {
    record SkuRow(long spuId, String name, String subtitle, long skuId, String skuName, String attrs,
                  BigDecimal price, int stock) {}

    // 缺货规格仍可查库存和详情，但已下架或删除的商品及规格不可见。
    String VISIBLE = """
        SELECT p.id AS spu_id,p.name,p.subtitle,s.id AS sku_id,s.sku_name,s.attrs,s.price,s.stock
        FROM product_sku s JOIN product_spu p ON s.spu_id=p.id JOIN category c ON p.category_id=c.id
        WHERE p.status=1 AND p.deleted=0 AND c.deleted=0 AND s.deleted=0
        """;

    @Select(VISIBLE + " AND p.id=#{id} ORDER BY s.id")
    List<SkuRow> details(long id);

    @Select("<script>" + VISIBLE + """
        AND s.id IN <foreach collection="ids" item="id" open="(" close=")" separator=",">#{id}</foreach>
        </script>
        """)
    List<SkuRow> variants(@Param("ids") List<Long> ids);
}
