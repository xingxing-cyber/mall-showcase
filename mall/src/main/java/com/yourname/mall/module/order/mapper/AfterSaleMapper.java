package com.yourname.mall.module.order.mapper;

import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Mapper
public interface AfterSaleMapper {
    @Select("SELECT carrier,tracking,shipped FROM shipment WHERE order_no=#{orderNo}")
    List<Map<String,Object>> shipments(@Param("orderNo") String orderNo);

    @Select("""
        SELECT id,amount,reason,prior_status AS priorStatus,decision,reply,created,reviewed
        FROM refund_request WHERE order_no=#{orderNo} ORDER BY id DESC
        """)
    List<Map<String,Object>> refunds(@Param("orderNo") String orderNo);

    @Insert("""
        INSERT INTO refund_request(order_no,prior_status,amount,reason) VALUES(#{orderNo},#{priorStatus},#{amount},#{reason})
        """)
    int request(@Param("orderNo") String orderNo, @Param("priorStatus") int priorStatus,
            @Param("amount") BigDecimal amount, @Param("reason") String reason);

    @Select("""
        SELECT prior_status FROM refund_request WHERE order_no=#{orderNo} AND id=#{requestId} AND decision=0 FOR UPDATE
        """)
    List<Integer> lockPending(@Param("orderNo") String orderNo, @Param("requestId") long requestId);

    @Update("""
        UPDATE refund_request SET decision=#{decision},reply=#{reply},reviewer=#{reviewer},reviewed=NOW() WHERE id=#{requestId}
        """)
    int decide(@Param("decision") int decision, @Param("reply") String reply, @Param("reviewer") long reviewer,
            @Param("requestId") long requestId);

    @Update("""
        UPDATE payment SET status=3 WHERE order_no=#{orderNo} AND status=1 AND pay_type=1 AND amount=#{amount}
        """)
    int reversePayment(@Param("orderNo") String orderNo, @Param("amount") BigDecimal amount);

    @Update("""
        UPDATE product_spu p JOIN (SELECT spu_id,SUM(quantity) qty FROM order_item WHERE order_no=#{orderNo} GROUP BY spu_id) i
        ON p.id=i.spu_id SET p.sales=GREATEST(0,p.sales-i.qty)
        """)
    int reverseSales(@Param("orderNo") String orderNo);

    @Select("SELECT COUNT(DISTINCT sku_id) FROM order_item WHERE order_no=#{orderNo}")
    Integer skuCount(@Param("orderNo") String orderNo);

    @Update("""
        UPDATE product_sku s JOIN stock_record r ON s.id=r.sku_id SET s.stock=s.stock+r.quantity
        WHERE r.order_no=#{orderNo} AND r.status=1
        """)
    int restoreStock(@Param("orderNo") String orderNo);

    @Update("UPDATE stock_record SET status=2 WHERE order_no=#{orderNo} AND status=1")
    int reverseStockRecords(@Param("orderNo") String orderNo);

    @Update("UPDATE orders SET close_time=NOW() WHERE id=#{orderId}")
    int markClosed(@Param("orderId") long orderId);
}
