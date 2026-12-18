package com.yourname.mall.module.ai.mapper;

import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface OrderInquiryMapper {
    record OrderSummary(long id, String number, int status, BigDecimal amount, LocalDateTime created, String items) {}

    String ITEMS = """
               (SELECT GROUP_CONCAT(CONCAT(i.product_name,
                   IF(COALESCE(i.sku_name,'')='', '', CONCAT('（',i.sku_name,'）')),
                   ' ×',i.quantity) ORDER BY i.id SEPARATOR '、')
                FROM order_item i WHERE i.order_id=o.id) AS items
        """;

    @Select("""
        SELECT o.id, o.order_no, o.status, o.pay_amount, o.create_time,
        """ + ITEMS + """
        FROM orders o WHERE user_id=#{userId} AND deleted=0
        AND (#{number} IS NULL OR order_no=#{number}) AND (#{status} IS NULL OR status=#{status})
        ORDER BY o.id DESC LIMIT #{limit}
        """)
    List<OrderSummary> recent(@Param("userId") long userId, @Param("number") String number,
            @Param("status") Integer status, @Param("limit") int limit);
}
