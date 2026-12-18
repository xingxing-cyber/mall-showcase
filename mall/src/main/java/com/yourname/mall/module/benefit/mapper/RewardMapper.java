package com.yourname.mall.module.benefit.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface RewardMapper {
    @Select("""
        SELECT reason,order_no AS orderNo,points_delta AS pointsDelta,growth_delta AS growthDelta,balance,created
        FROM reward_ledger WHERE user_id=#{userId} ORDER BY id DESC LIMIT 15 OFFSET #{offset}
        """)
    List<Map<String,Object>> ledger(@Param("userId") long userId, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM reward_ledger WHERE user_id=#{userId}")
    Long ledgerCount(@Param("userId") long userId);

    @Select("""
        SELECT COUNT(*) FROM user_coupon u JOIN coupon_campaign c ON u.campaign_id=c.id WHERE user_id=#{userId} AND order_no IS NULL AND c.ends>NOW()
        """)
    Long couponCount(@Param("userId") long userId);
}
