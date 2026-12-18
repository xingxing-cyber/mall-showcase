package com.yourname.mall.module.benefit.mapper;

import com.yourname.mall.module.benefit.vo.RewardAccount;

import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Mapper
public interface BenefitMapper {
    record Discount(long id, String title, String kind, BigDecimal value) {}

    @Insert("INSERT INTO reward_account(user_id) VALUES(#{user}) ON DUPLICATE KEY UPDATE user_id=user_id")
    int ensureAccount(@Param("user") long user);

    @Update("""
        UPDATE reward_account SET points=points+#{points},growth=growth+#{growth} WHERE user_id=#{user}
        """)
    int adjust(@Param("points") long points, @Param("growth") long growth, @Param("user") long user);

    @Insert("""
        INSERT INTO reward_ledger(user_id,reason,order_no,points_delta,growth_delta,balance)
        SELECT user_id,#{reason},#{orderNo},#{points},#{growth},points FROM reward_account WHERE user_id=#{user}
        """)
    int appendLedger(@Param("reason") String reason, @Param("orderNo") String orderNo,
            @Param("points") long points, @Param("growth") long growth, @Param("user") long user);

    @Update("""
        UPDATE reward_account SET checkin_day=CURRENT_DATE WHERE user_id=#{user} AND (checkin_day IS NULL OR checkin_day<CURRENT_DATE)
        """)
    int checkIn(@Param("user") long user);

    @Update("""
        UPDATE user_coupon SET order_no=#{orderNo} WHERE user_id=#{user} AND campaign_id=#{couponId} AND order_no IS NULL
        """)
    int reserve(@Param("orderNo") String orderNo, @Param("user") long user, @Param("couponId") long couponId);

    @Insert("""
        INSERT INTO order_benefit(order_no,user_id,tier,member_discount,coupon_id,coupon_title,coupon_discount,points_used)
        VALUES(#{orderNo},#{user},#{tier},#{memberDiscount},#{couponId},#{title},#{couponDiscount},#{pointsUsed})
        """)
    int saveSnapshot(@Param("orderNo") String orderNo, @Param("user") long user, @Param("tier") String tier,
            @Param("memberDiscount") BigDecimal memberDiscount, @Param("couponId") Long couponId,
            @Param("title") String title, @Param("couponDiscount") BigDecimal couponDiscount,
            @Param("pointsUsed") long pointsUsed);

    @Update("""
        UPDATE order_benefit SET earned=#{earned} WHERE order_no=#{orderNo} AND reversed=0 AND earned=0
        """)
    int earn(@Param("earned") long earned, @Param("orderNo") String orderNo);

    @Update("UPDATE order_benefit SET reversed=1 WHERE order_no=#{orderNo} AND reversed=0")
    int reverse(@Param("orderNo") String orderNo);

    @Select("SELECT coupon_id,points_used,earned FROM order_benefit WHERE order_no=#{orderNo} FOR UPDATE")
    Map<String,Object> lockSnapshot(@Param("orderNo") String orderNo);

    @Update("UPDATE user_coupon SET order_no=NULL WHERE order_no=#{orderNo} AND user_id=#{user}")
    int releaseCoupon(@Param("orderNo") String orderNo, @Param("user") long user);

    @Select("""
        SELECT tier,member_discount AS memberDiscount,coupon_title AS couponTitle,coupon_discount AS couponDiscount,
               points_used AS pointsUsed,earned,reversed FROM order_benefit WHERE order_no=#{orderNo}
        """)
    List<Map<String,Object>> snapshot(@Param("orderNo") String orderNo);

    @Select("""
        <script>
        SELECT points,growth,COALESCE(checkin_day=CURRENT_DATE,0) AS checkedIn
        FROM reward_account WHERE user_id=#{user}
        <if test="lock">FOR UPDATE</if>
        </script>
        """)
    RewardAccount account(@Param("user") long user, @Param("lock") boolean lock);

    @Select("""
        <script>
        SELECT c.id,c.title,c.kind,c.discount FROM user_coupon u JOIN coupon_campaign c ON c.id=u.campaign_id
        WHERE u.user_id=#{user} AND u.order_no IS NULL AND c.starts &lt;= NOW() AND c.ends &gt; NOW()
        AND c.threshold_amount &lt;= #{memberPrice}
        <choose>
            <when test="couponId != null">AND c.id=#{couponId} FOR UPDATE</when>
            <otherwise>ORDER BY c.ends,c.id</otherwise>
        </choose>
        </script>
        """)
    List<Discount> coupons(@Param("user") long user, @Param("memberPrice") BigDecimal memberPrice,
            @Param("couponId") Long couponId);
}
