package com.yourname.mall.module.benefit.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface CouponMapper {
    @Select("SELECT NOW()")
    LocalDateTime now();

    @Insert("""
        INSERT INTO coupon_campaign(title,kind,threshold_amount,discount,quota,starts,ends) VALUES(#{title},#{kind},#{threshold},#{discount},#{quota},#{starts},#{ends})
        """)
    int create(@Param("title") String title, @Param("kind") String kind, @Param("threshold") BigDecimal threshold,
            @Param("discount") BigDecimal discount, @Param("quota") int quota,
            @Param("starts") LocalDateTime starts, @Param("ends") LocalDateTime ends);

    @Select("SELECT LAST_INSERT_ID()")
    Long lastId();

    @Update("UPDATE coupon_campaign SET enabled=#{enabled} WHERE id=#{id} AND ends>NOW()")
    int setEnabled(@Param("enabled") boolean enabled, @Param("id") long id);

    @Select("""
        SELECT id FROM `user` WHERE id=#{userId} AND status=0 AND deleted=0 AND username<>'admin' AND id NOT IN (SELECT user_id FROM staff_role) FOR SHARE
        """)
    List<Long> lockBuyer(@Param("userId") long userId);

    @Select("SELECT title FROM coupon_campaign WHERE id=#{id}")
    String title(@Param("id") long id);

    @Update("""
        UPDATE coupon_campaign SET claimed=claimed+1 WHERE id=#{id} AND enabled=1 AND claimed<quota AND starts<=NOW() AND ends>NOW()
        """)
    int claim(@Param("id") long id);

    @Select("SELECT user_id FROM user_coupon WHERE user_id=#{userId} AND campaign_id=#{id} FOR UPDATE")
    List<Long> lockClaim(@Param("userId") long userId, @Param("id") long id);

    @Insert("INSERT INTO user_coupon(user_id,campaign_id) VALUES(#{userId},#{id})")
    int grant(@Param("userId") long userId, @Param("id") long id);

    @Select("""
        <script>
        SELECT c.id,c.title,c.kind,c.threshold_amount AS threshold,c.discount,c.starts,c.ends,
               c.quota,c.claimed,c.enabled,
               CASE WHEN NOW()>=c.ends THEN '已结束' WHEN NOW()&lt;c.starts THEN '未开始'
                    WHEN c.enabled=0 THEN '已暂停' WHEN c.claimed>=c.quota THEN '已领完' ELSE '发放中' END AS state
        ,u.order_no AS orderNo, CASE WHEN u.user_id IS NULL THEN '可领取'
         WHEN u.order_no IS NOT NULL THEN '已使用' WHEN c.ends&lt;=NOW() THEN '已过期' ELSE '可使用' END AS usageState
        FROM coupon_campaign c LEFT JOIN user_coupon u ON c.id=u.campaign_id AND u.user_id=#{userId}
        <choose>
          <when test="mine">WHERE u.user_id IS NOT NULL</when>
          <otherwise>WHERE c.enabled=1 AND c.starts &lt;= NOW() AND c.ends &gt; NOW()
            AND (c.claimed &lt; c.quota OR u.user_id IS NOT NULL)</otherwise>
        </choose>
        ORDER BY (u.order_no IS NULL AND c.ends&gt;NOW()) DESC,c.ends,c.id
        </script>
        """)
    Page<Map<String,Object>> available(Page<?> page, @Param("userId") long userId, @Param("mine") boolean mine);

    @Select("""
        SELECT c.id,c.title,c.kind,c.threshold_amount AS threshold,c.discount,c.starts,c.ends,
               c.quota,c.claimed,c.enabled,
               CASE WHEN NOW()>=c.ends THEN '已结束' WHEN NOW()<c.starts THEN '未开始'
                    WHEN c.enabled=0 THEN '已暂停' WHEN c.claimed>=c.quota THEN '已领完' ELSE '发放中' END AS state
        ,(SELECT COUNT(*) FROM user_coupon u WHERE u.campaign_id=c.id AND u.order_no IS NOT NULL) AS used
        FROM coupon_campaign c
        WHERE (#{buyer} IS NULL OR c.id IN (-101,-102,-103) OR EXISTS(SELECT 1 FROM demo_guest d WHERE d.user_id=#{buyer} AND d.campaign_id=c.id))
        ORDER BY c.id DESC
        """)
    Page<Map<String,Object>> management(Page<?> page,@Param("buyer") Long buyer);
}
