package com.yourname.mall.module.admin.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

import java.util.Map;

@Mapper
public interface CatalogMapper {
    @Update("UPDATE product_spu SET status=#{status},content_version=content_version+1 WHERE id=#{id}")
    int setStatus(@Param("status") int status, @Param("id") long id);

    @Update("""
        UPDATE product_sku SET stock=#{stock} WHERE id=#{id} AND deleted=0 AND stock=#{originalStock}
        """)
    int changeStock(@Param("stock") int stock, @Param("id") long id, @Param("originalStock") int originalStock);

    @Select("SELECT COUNT(*) FROM stock_record WHERE sku_id=#{skuId} AND status=0")
    Long reservations(@Param("skuId") long skuId);

    @Select("""
        <script>
        SELECT p.id,p.name,p.main_image AS mainImage,p.price,p.sales,p.status,p.category_id AS categoryId,
            (SELECT name FROM category WHERE id=p.category_id) AS categoryName,
            (SELECT COALESCE(SUM(stock),0) FROM product_sku WHERE spu_id=p.id AND deleted=0) AS stock,
            (SELECT MIN(stock) FROM product_sku WHERE spu_id=p.id AND deleted=0) AS minStock,
            IF(p.status=1,'在售','已下架') AS statusName
        FROM product_spu p WHERE p.deleted=0 AND p.name LIKE #{term}
        <if test="status != null">AND p.status=#{status}</if>
        ORDER BY p.id DESC
        </script>
        """)
    Page<Map<String,Object>> products(Page<?> page, @Param("term") String term, @Param("status") Integer status);

    @Select("""
        <script>
        SELECT s.id,s.sku_name AS skuName,s.stock,p.name,p.status,p.id AS productId
        FROM product_sku s JOIN product_spu p ON p.id=s.spu_id
        WHERE s.deleted=0 AND p.deleted=0 AND (p.name LIKE #{term} OR s.sku_name LIKE #{term})
        <if test="productId != null">AND p.id=#{productId}</if>
        <if test="status != null">AND p.status=#{status}</if>
        <if test="level == 'warning'">AND s.stock &lt;= #{threshold}</if>
        <if test="level == 'low'">AND s.stock BETWEEN 1 AND #{threshold}</if>
        <if test="level == 'empty'">AND s.stock=0</if>
        ORDER BY s.stock,s.id
        </script>
        """)
    Page<Map<String,Object>> inventory(Page<?> page, @Param("term") String term, @Param("level") String level,
            @Param("productId") Long productId, @Param("status") Integer status, @Param("threshold") int threshold);
}
