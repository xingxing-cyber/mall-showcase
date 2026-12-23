package com.yourname.mall.module.message.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderMessageMapper {
    @Insert("""
        INSERT INTO shop_message(recipient,order_no,kind,title,body)
        SELECT recipient,order_no,kind,title,body FROM message_outbox WHERE event_id=#{event} AND state<>'DONE'
        """)
    int deliver(String event);
}
