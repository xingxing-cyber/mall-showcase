package com.yourname.mall.module.pay.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface PaymentSalesMapper {
    @Update("""
        UPDATE product_spu p JOIN (SELECT spu_id,SUM(quantity) qty FROM order_item
        WHERE order_no=#{orderNo} GROUP BY spu_id) i ON p.id=i.spu_id SET p.sales=p.sales+i.qty
        """)
    int incrementSales(@Param("orderNo") String orderNo);
}
