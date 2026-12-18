package com.yourname.mall.module.product.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface DiscoveryMapper {
    @Select("""
        SELECT b.id AS bannerId,p.id,b.title AS name,b.subtitle,COALESCE(NULLIF(b.image,''),p.main_image) AS mainImage,p.price
        FROM home_banner b JOIN product_spu p ON b.spu_id=p.id
        WHERE b.enabled=1 AND p.deleted=0 AND p.status=1 ORDER BY b.sort_order,b.id
        """)
    List<Map<String,Object>> banners();

    @Select("""
        SELECT p.id,p.name,p.subtitle,p.main_image AS mainImage,p.price,p.sales FROM product_spu p
        WHERE p.deleted=0 AND p.status=1 AND EXISTS (
            SELECT 1 FROM product_sku s WHERE s.spu_id=p.id AND s.deleted=0 AND s.stock>0)
        ORDER BY p.sales DESC,p.id DESC LIMIT 6
        """)
    List<Map<String,Object>> hot();

    @Select("""
        SELECT p.id,p.name,p.subtitle,p.main_image AS mainImage,p.price,p.sales FROM product_spu p
        WHERE p.deleted=0 AND p.status=1 AND EXISTS (
            SELECT 1 FROM product_sku s WHERE s.spu_id=p.id AND s.deleted=0 AND s.stock>0)
        ORDER BY p.create_time DESC,p.id DESC LIMIT 6
        """)
    List<Map<String,Object>> fresh();

    @Select("SELECT COUNT(*) FROM home_banner")
    long bannerCount();

    @Select("""
        SELECT p.id,p.name,p.subtitle,p.main_image AS mainImage,p.price,p.sales FROM product_spu p
        LEFT JOIN (
            SELECT a.category_id, SUM(IF(m.kind='favorites',4,1)) AS score, MAX(m.touched) AS latest
            FROM product_mark m JOIN product_spu a ON a.id=m.spu_id
            WHERE m.user_id=#{userId} AND a.deleted=0 AND a.status=1 GROUP BY a.category_id
        ) pref ON pref.category_id=p.category_id
        WHERE p.deleted=0 AND p.status=1 AND EXISTS (
            SELECT 1 FROM product_sku s WHERE s.spu_id=p.id AND s.deleted=0 AND s.stock>0)
        ORDER BY pref.score DESC,pref.latest DESC,p.sales DESC,p.id DESC LIMIT 6
        """)
    List<Map<String,Object>> personal(@Param("userId") long userId);
}
