package com.yourname.mall.module.ai.mapper;

import org.apache.ibatis.annotations.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ChatCardMapper {
    @Insert("""
        <script>
        INSERT INTO ai_chat_card(message_id,position_no,sku_id,order_id) VALUES
        <foreach collection="ids" item="id" index="i" separator=",">
          (#{message},#{i},<choose><when test="orders">NULL,#{id}</when><otherwise>#{id},NULL</otherwise></choose>)
        </foreach>
        </script>
        """)
    void link(@Param("message") long message, @Param("orders") boolean orders, @Param("ids") List<Long> ids);

    record Sku(long messageId, long spuId, String name, String image, long skuId, String skuName,
               BigDecimal price, int stock) {}

    @Select("""
        <script>
        SELECT m.id AS message_id,p.id AS spu_id,p.name,COALESCE(NULLIF(s.image,''),p.main_image) AS image,s.id AS sku_id,s.sku_name,s.price,s.stock
        FROM ai_chat_message m JOIN ai_chat_card a ON a.message_id=m.id
        JOIN product_sku s ON s.id=a.sku_id JOIN product_spu p ON p.id=s.spu_id
        JOIN category c ON c.id=p.category_id
        WHERE m.session_id=#{session} AND m.role IN ('assistant','agent_assistant') AND p.status=1 AND p.deleted=0
          AND c.deleted=0 AND s.deleted=0 AND s.stock>0
        <if test="message!=null">AND m.id=#{message}</if>
        ORDER BY m.id,a.position_no
        </script>
        """)
    List<Sku> products(@Param("session") long session, @Param("message") Long message);

    record OrderRow(long messageId, String number, int status, BigDecimal amount, LocalDateTime created,
                    String image, String items) {}

    @Select("""
        <script>
        SELECT m.id,o.order_no,o.status,o.pay_amount,o.create_time,
               (SELECT i.product_image FROM order_item i WHERE i.order_id=o.id ORDER BY i.id LIMIT 1) AS image,
        """ + OrderInquiryMapper.ITEMS + """
        FROM ai_chat_message m JOIN ai_chat_card a ON a.message_id=m.id JOIN orders o ON o.id=a.order_id
        WHERE m.session_id=#{session} AND m.role='order_assistant' AND o.user_id=#{uid} AND o.deleted=0
        <if test="message!=null">AND m.id=#{message}</if>
        ORDER BY m.id,a.position_no
        </script>
        """)
    List<OrderRow> orders(@Param("uid") long uid, @Param("session") long session, @Param("message") Long message);
}
