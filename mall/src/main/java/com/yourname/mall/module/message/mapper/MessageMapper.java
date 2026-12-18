package com.yourname.mall.module.message.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

import java.util.Map;

@Mapper
public interface MessageMapper {
    @Insert("""
        INSERT INTO message_read(user_id,message_id)
        SELECT #{user},m.id FROM shop_message m WHERE (m.recipient=#{user} OR m.recipient IS NULL)
            AND m.withdrawn IS NULL AND (#{id} IS NULL OR m.id=#{id})
        ON DUPLICATE KEY UPDATE read_at=message_read.read_at
        """)
    int markRead(@Param("user") long user, @Param("id") Long id);

    @Insert("INSERT INTO shop_message(kind,title,body) VALUES('notice',#{title},#{body})")
    int publish(@Param("title") String title, @Param("body") String body);

    @Select("SELECT LAST_INSERT_ID()")
    Long lastId();

    @Update("""
        UPDATE shop_message SET withdrawn=NOW() WHERE id=#{id} AND kind='notice' AND withdrawn IS NULL
        """)
    int withdraw(@Param("id") long id);

    @Select("""
        SELECT COUNT(*)
        FROM shop_message m LEFT JOIN message_read r ON r.message_id=m.id AND r.user_id=#{user}
        WHERE (m.recipient=#{user} OR m.recipient IS NULL) AND m.withdrawn IS NULL AND r.message_id IS NULL
        """)
    long unread(@Param("user") long user);

    @Select("""
        <script>
        SELECT m.id,m.kind,m.title,m.body,m.order_no AS orderNo,m.created,r.read_at AS readAt
        FROM shop_message m LEFT JOIN message_read r ON r.message_id=m.id AND r.user_id=#{user}
        WHERE (m.recipient=#{user} OR m.recipient IS NULL) AND m.withdrawn IS NULL
        <if test="unreadOnly">AND r.message_id IS NULL</if>
        ORDER BY m.id DESC
        </script>
        """)
    Page<Map<String,Object>> inbox(Page<?> page, @Param("user") long user, @Param("unreadOnly") boolean unreadOnly);

    @Select("""
        SELECT id,title,body,created,withdrawn FROM shop_message WHERE kind='notice'
        ORDER BY id DESC
        """)
    Page<Map<String,Object>> announcements(Page<?> page);
}
