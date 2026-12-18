package com.yourname.mall.module.message.mapper;

import org.apache.ibatis.annotations.*;

@Mapper
public interface OrderMessageMapper {
    @Insert("""
        INSERT INTO shop_message(recipient,order_no,kind,title,body) VALUES(#{recipient},#{orderNo},#{kind},#{title},#{body})
        """)
    int send(@Param("recipient") long recipient, @Param("orderNo") String orderNo, @Param("kind") String kind,
            @Param("title") String title, @Param("body") String body);
}
