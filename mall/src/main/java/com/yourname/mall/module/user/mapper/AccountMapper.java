package com.yourname.mall.module.user.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface AccountMapper {
    @Update("UPDATE `user` SET nickname=#{nickname},avatar=#{avatar} WHERE id=#{userId} AND deleted=0")
    int updateProfile(@Param("nickname") String nickname, @Param("avatar") String avatar,
            @Param("userId") long userId);

    @Select("SELECT password FROM `user` WHERE id=#{userId} FOR UPDATE")
    String lockPassword(@Param("userId") long userId);

    @Update("UPDATE `user` SET password=#{password} WHERE id=#{userId}")
    int changePassword(@Param("password") String password, @Param("userId") long userId);

    @Select("""
        SELECT status, COUNT(*) AS total FROM orders WHERE user_id=#{userId} AND deleted=0 GROUP BY status
        """)
    List<Map<String,Object>> summary(@Param("userId") long userId);

    @Select("""
        SELECT p.id,p.name,p.main_image AS mainImage,p.price,IF(p.deleted=0,p.status,0) AS status,
               DATE_FORMAT(m.touched,'%Y-%m-%d') AS day
        FROM product_mark m JOIN product_spu p ON m.spu_id=p.id
        WHERE m.user_id=#{userId} AND kind=#{kind} ORDER BY touched DESC
        """)
    List<Map<String,Object>> marks(@Param("userId") long userId, @Param("kind") String kind);

    @Select("""
        SELECT COUNT(*) FROM product_mark WHERE user_id=#{userId} AND kind='favorites' AND spu_id=#{productId}
        """)
    Integer favorite(@Param("userId") long userId, @Param("productId") long productId);

    @Insert("""
        INSERT INTO product_mark(user_id,kind,spu_id) SELECT #{userId},#{kind},id FROM product_spu
        WHERE id=#{productId} AND status=1 AND deleted=0 ON DUPLICATE KEY UPDATE touched=CURRENT_TIMESTAMP(6)
        """)
    int mark(@Param("userId") long userId, @Param("kind") String kind, @Param("productId") long productId);

    @Delete("DELETE FROM product_mark WHERE user_id=#{userId} AND kind=#{kind} AND spu_id=#{productId}")
    int unmark(@Param("userId") long userId, @Param("kind") String kind, @Param("productId") long productId);

    @Delete("DELETE FROM product_mark WHERE user_id=#{userId} AND kind='history'")
    int clearHistory(@Param("userId") long userId);
}
