package com.yourname.mall.module.review.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface ReviewMapper {
    @Insert("""
        INSERT INTO review(user_id,order_id,order_item_id,spu_id,sku_id,rating,content,images)
        SELECT o.user_id,o.id,i.id,i.spu_id,i.sku_id,#{rating},#{content},#{images}
        FROM order_item i JOIN orders o ON o.id=i.order_id
        WHERE i.id=#{orderItemId} AND o.user_id=#{userId} AND o.status=#{status} AND o.deleted=0
        """)
    int create(@Param("rating") int rating, @Param("content") String content, @Param("images") String images,
            @Param("orderItemId") long orderItemId, @Param("userId") long userId, @Param("status") int status);

    @Select("""
        SELECT COUNT(*) AS total, COALESCE(ROUND(AVG(rating),1),0) AS average
        FROM review r LEFT JOIN review_management m ON m.review_id=r.id
        WHERE r.spu_id=#{spuId} AND r.deleted=0 AND COALESCE(m.hidden,0)=0
        """)
    Map<String,Object> summary(@Param("spuId") long spuId);

    @Select("""
        SELECT r.id,r.rating,r.content,r.images,r.create_time AS createTime,i.sku_name AS skuName,m.reply,m.replied_at AS repliedAt,
               CONCAT(LEFT(COALESCE(NULLIF(u.nickname,''),'买家'),1),'***') AS author
        FROM review r JOIN order_item i ON i.id=r.order_item_id LEFT JOIN `user` u ON u.id=r.user_id
        LEFT JOIN review_management m ON m.review_id=r.id
        WHERE r.spu_id=#{spuId} AND r.deleted=0 AND COALESCE(m.hidden,0)=0 ORDER BY r.id DESC LIMIT 10 OFFSET #{offset}
        """)
    List<Map<String,Object>> visible(@Param("spuId") long spuId, @Param("offset") long offset);

    @Select("SELECT id FROM review WHERE id=#{id} AND deleted=0 FOR UPDATE")
    List<Long> lockReview(@Param("id") long id);

    @Insert("""
        INSERT INTO review_management(review_id,reply,replied_at) VALUES(#{id},#{reply},NOW())
        ON DUPLICATE KEY UPDATE reply=#{reply},replied_at=NOW()
        """)
    int reply(@Param("id") long id, @Param("reply") String reply);

    @Insert("""
        INSERT INTO review_management(review_id,hidden) VALUES(#{id},#{hidden}) ON DUPLICATE KEY UPDATE hidden=#{hidden}
        """)
    int visibility(@Param("id") long id, @Param("hidden") boolean hidden);

    @Select("""
        <script>
        SELECT r.id,r.rating,r.content,r.images,r.create_time AS createTime,i.product_name AS productName,
               i.sku_name AS skuName,u.username,m.reply,COALESCE(m.hidden,0) AS hidden
        FROM review r JOIN order_item i ON i.id=r.order_item_id LEFT JOIN `user` u ON u.id=r.user_id
        LEFT JOIN review_management m ON m.review_id=r.id
        WHERE r.deleted=0 AND (i.product_name LIKE #{term} OR r.content LIKE #{term} OR u.username LIKE #{term})
        <if test="rating != null">AND r.rating=#{rating}</if>
        <if test="state == 'hidden'">AND m.hidden=1</if>
        <if test="state == 'visible' or state == 'pending'">AND COALESCE(m.hidden,0)=0</if>
        <if test="state == 'pending'">AND m.reply IS NULL</if>
        ORDER BY r.id DESC
        </script>
        """)
    Page<Map<String,Object>> management(Page<?> page, @Param("term") String term, @Param("rating") Integer rating,
            @Param("state") String state);
}
