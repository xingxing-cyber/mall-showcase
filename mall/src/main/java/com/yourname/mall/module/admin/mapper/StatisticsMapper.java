package com.yourname.mall.module.admin.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface StatisticsMapper {
    // Temporary guest snapshots and checkouts must not multiply the shared dashboard totals.
    @Select("""
        SELECT COUNT(*) AS paidOrders, COALESCE(SUM(pay_amount),0) AS revenue,
               COUNT(CASE WHEN status=1 THEN 1 END) AS toShip
        FROM orders WHERE deleted=0 AND status IN (1,2,3,6) AND user_id NOT IN (SELECT user_id FROM demo_guest WHERE user_id>0)
        """)
    Map<String,Object> totals();

    @Select("""
        SELECT COALESCE(SUM(i.quantity),0) FROM order_item i JOIN orders o ON i.order_id=o.id
        WHERE o.deleted=0 AND o.status IN (1,2,3,6)
          AND o.user_id NOT IN (SELECT user_id FROM demo_guest WHERE user_id>0)
        """)
    Long units();

    @Select("""
        SELECT DATE_FORMAT(pay_time,'%Y-%m-%d') AS day, SUM(pay_amount) AS revenue, COUNT(*) AS orders
        FROM orders WHERE deleted=0 AND status IN (1,2,3,6) AND user_id NOT IN (SELECT user_id FROM demo_guest WHERE user_id>0) AND pay_time>=CURRENT_DATE - INTERVAL 6 DAY
        GROUP BY day ORDER BY day
        """)
    List<Map<String,Object>> weeklyTrend();

    @Select("""
        SELECT i.spu_id AS id, MAX(i.product_name) AS name, SUM(i.quantity) AS units, SUM(i.total_price) AS amount
        FROM order_item i JOIN orders o ON o.id=i.order_id WHERE o.deleted=0 AND o.status IN (1,2,3,6)
          AND o.user_id NOT IN (SELECT user_id FROM demo_guest WHERE user_id>0)
        GROUP BY i.spu_id ORDER BY units DESC, id LIMIT 5
        """)
    List<Map<String,Object>> bestSellers();

    @Select("""
        SELECT COUNT(*) FROM refund_request r JOIN orders o ON o.order_no=r.order_no WHERE o.deleted=0 AND r.decision=0
          AND o.user_id NOT IN (SELECT user_id FROM demo_guest WHERE user_id>0)
        """)
    Long refunds();

    @Select("""
        SELECT COUNT(*) FROM product_sku s JOIN product_spu p ON s.spu_id=p.id
        WHERE s.deleted=0 AND p.deleted=0 AND p.status=1 AND s.stock<=#{threshold}
        """)
    Long stockAlerts(@Param("threshold") int threshold);

    @Select("""
        SELECT i.spu_id AS id,MAX(i.product_name) AS name,SUM(i.quantity) AS units,SUM(i.total_price) AS amount
        FROM order_item i JOIN orders o ON o.id=i.order_id
        WHERE o.deleted=0 AND o.status IN (1,2,3,6)
          AND o.user_id NOT IN (SELECT user_id FROM demo_guest WHERE user_id>0) AND o.pay_time>=CURRENT_DATE-INTERVAL #{intervalDays} DAY
        GROUP BY i.spu_id ORDER BY units DESC,id LIMIT 10
        """)
    List<Map<String,Object>> ranking(@Param("intervalDays") int intervalDays);

    @Select("""
        WITH RECURSIVE dates AS (
            SELECT CURRENT_DATE AS d UNION ALL SELECT d-INTERVAL 1 DAY FROM dates
            WHERE d>CURRENT_DATE-INTERVAL #{intervalDays} DAY
        ), paid AS (
            SELECT DATE(pay_time) d, COUNT(*) AS qty, SUM(pay_amount) AS revenue
            FROM orders WHERE deleted=0 AND status IN (1,2,3,6) AND user_id NOT IN (SELECT user_id FROM demo_guest WHERE user_id>0)
              AND pay_time>=CURRENT_DATE-INTERVAL #{intervalDays} DAY GROUP BY DATE(pay_time)
        ), buyers AS (
            SELECT DATE(create_time) d,COUNT(*) AS qty FROM `user` WHERE deleted=0 AND username<>'admin' AND id NOT IN (SELECT user_id FROM staff_role)
              AND id NOT IN (SELECT user_id FROM demo_guest WHERE user_id>0)
              AND create_time>=CURRENT_DATE-INTERVAL #{intervalDays} DAY GROUP BY DATE(create_time)
        ), refunds AS (
            SELECT DATE(reviewed) d,COUNT(*) AS qty,SUM(amount) AS amount FROM refund_request r JOIN orders o ON o.order_no=r.order_no
            WHERE decision=1 AND o.user_id NOT IN (SELECT user_id FROM demo_guest WHERE user_id>0) AND reviewed>=CURRENT_DATE-INTERVAL #{intervalDays} DAY GROUP BY DATE(reviewed)
        )
        SELECT DATE_FORMAT(dates.d,'%Y-%m-%d') AS day,COALESCE(paid.qty,0) AS orders,
               COALESCE(paid.revenue,0) AS revenue,COALESCE(buyers.qty,0) AS buyers,
               COALESCE(refunds.qty,0) AS refunds,COALESCE(refunds.amount,0) AS refunded
        FROM dates LEFT JOIN paid USING(d) LEFT JOIN buyers USING(d) LEFT JOIN refunds USING(d)
        ORDER BY dates.d
        """)
    List<Map<String,Object>> trend(@Param("intervalDays") int intervalDays);
}
