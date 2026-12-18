package com.yourname.mall.module.admin.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface BannerMapper {
    @Select("""
        SELECT b.id,b.spu_id AS spuId,b.title,b.subtitle,b.image,b.sort_order AS sort,b.enabled,
               p.name AS productName,p.main_image AS productImage,IF(p.status=1 AND p.deleted=0,1,0) AS available
        FROM home_banner b LEFT JOIN product_spu p ON p.id=b.spu_id ORDER BY b.sort_order,b.id
        """)
    List<Map<String,Object>> list();

    @Select("SELECT COUNT(*) FROM product_spu WHERE id=#{spuId} AND status=1 AND deleted=0")
    Long available(@Param("spuId") long spuId);

    @Insert("""
        INSERT INTO home_banner(spu_id,title,subtitle,image,sort_order,enabled) VALUES(#{spuId},#{title},#{subtitle},#{image},#{sort},#{enabled})
        """)
    int create(@Param("spuId") long spuId, @Param("title") String title, @Param("subtitle") String subtitle,
            @Param("image") String image, @Param("sort") int sort, @Param("enabled") boolean enabled);

    @Select("SELECT LAST_INSERT_ID()")
    Long lastId();

    @Update("""
        UPDATE home_banner SET spu_id=#{spuId},title=#{title},subtitle=#{subtitle},image=#{image},sort_order=#{sort},enabled=#{enabled} WHERE id=#{id}
        """)
    int edit(@Param("spuId") long spuId, @Param("title") String title, @Param("subtitle") String subtitle,
            @Param("image") String image, @Param("sort") int sort, @Param("enabled") boolean enabled,
            @Param("id") long id);

    @Delete("DELETE FROM home_banner WHERE id=#{id}")
    int delete(@Param("id") long id);
}
