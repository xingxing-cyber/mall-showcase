package com.yourname.mall.module.order.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;
import static com.yourname.mall.module.demo.mapper.DemoMapper.SAMPLES;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@Mapper
public interface AdminOrderMapper {
    @Select("""
        SELECT (SELECT COUNT(*) FROM orders WHERE deleted=0 AND status=1) AS shipments,
               (SELECT COUNT(*) FROM refund_request r JOIN orders o ON o.order_no=r.order_no
                WHERE o.deleted=0 AND r.decision=0) AS refunds
        """)
    Map<String,Object> pendingCounts();

    @Insert("INSERT INTO shipment(order_no,carrier,tracking) VALUES(#{orderNo},#{carrier},#{tracking})")
    int ship(@Param("orderNo") String orderNo, @Param("carrier") String carrier,
            @Param("tracking") String tracking);

    @Select("""
        <script>
        SELECT id,order_no AS orderNo,create_time AS createTime,pay_amount AS payAmount,status
        <if test="!export">,receiver_info AS receiverInfo,remark</if>
        FROM orders WHERE deleted=0
        <if test="buyer != null">AND (user_id=#{buyer} OR user_id IN """ + SAMPLES + """
        )</if>
        <if test="status != null">AND status=#{status}</if>
        <if test="keyword != null">AND order_no LIKE #{keyword}</if>
        <if test="start != null">AND create_time &gt;= #{start}</if>
        <if test="end != null">AND create_time &lt; #{end}</if>
        <if test="minAmount != null">AND pay_amount &gt;= #{minAmount}</if>
        <if test="maxAmount != null">AND pay_amount &lt;= #{maxAmount}</if>
        ORDER BY id DESC
        </script>
        """)
    Page<Map<String,Object>> orders(Page<?> page, @Param("export") boolean export, @Param("status") Integer status,
            @Param("keyword") String keyword, @Param("start") LocalDate start, @Param("end") LocalDate end,
            @Param("minAmount") BigDecimal minAmount, @Param("maxAmount") BigDecimal maxAmount, @Param("buyer") Long buyer);

    @Select("""
        <script>
        SELECT o.id, o.order_no AS orderNo, o.status, o.pay_amount AS payAmount,
               o.receiver_info AS receiverInfo, o.remark,
               s.carrier,s.tracking,COALESCE(s.shipped,o.ship_time) AS shipped,o.pay_time AS paid
        FROM orders o LEFT JOIN shipment s ON s.order_no=o.order_no
        WHERE o.deleted=0 AND (o.status=1 OR s.order_no IS NOT NULL OR o.ship_time IS NOT NULL)
        <if test="buyer != null">AND (o.user_id=#{buyer} OR o.user_id IN """ + SAMPLES + """
        )</if>
        AND (o.order_no LIKE #{term} OR s.tracking LIKE #{term} OR s.carrier LIKE #{term})
        <if test="state == 0">AND o.status=1</if>
        <if test="state == 1">AND o.status!=1</if>
        ORDER BY (o.status=1) DESC, COALESCE(s.shipped,o.ship_time,o.pay_time) DESC, o.id DESC
        </script>
        """)
    Page<Map<String,Object>> shipments(Page<?> page, @Param("term") String term, @Param("state") int state, @Param("buyer") Long buyer);

    @Select("""
        <script>
        SELECT o.id, o.order_no AS orderNo, o.status, o.pay_amount AS payAmount,
               o.receiver_info AS receiverInfo, o.remark,
               r.id AS refundId, r.reason, r.amount, r.created, r.decision, r.reply, r.reviewed
        FROM refund_request r JOIN orders o ON o.order_no=r.order_no
        WHERE o.deleted=0 <if test="buyer != null">AND (o.user_id=#{buyer} OR o.user_id IN """ + SAMPLES + """
        )</if>
        AND (o.order_no LIKE #{term} OR r.reason LIKE #{term})
        <if test="state != -1">AND r.decision=#{state}</if>
        ORDER BY (r.decision=0) DESC, r.id DESC
        </script>
        """)
    Page<Map<String,Object>> refunds(Page<?> page, @Param("term") String term, @Param("state") int state, @Param("buyer") Long buyer);
}
