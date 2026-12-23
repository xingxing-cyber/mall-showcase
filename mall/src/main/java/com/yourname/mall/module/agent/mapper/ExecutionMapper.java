package com.yourname.mall.module.agent.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;

@Mapper
public interface ExecutionMapper {
    @Insert("INSERT INTO ai_agent_execution(message_id,events) VALUES(#{message},#{events})")
    void save(long message,String events);

    @Update("UPDATE ai_agent_execution SET plan_id=#{plan} WHERE message_id=#{message}")
    void link(long message,long plan);

    record Row(long id, LocalDateTime created, String summary, int tokenCount, String events,
               Long planId, String planState, LocalDateTime decided, Long expiresAt,String rating) {}

    // 清单移动到追问下方时，原报价和追问均能关联同一决策。查询时排除已经过期的待办。
    String QUERY = """
        SELECT t.message_id AS id, m.create_time AS created, t.summary,m.token_count, e.events,
               p.id AS plan_id,IF(p.state='PENDING' AND #{now} >= p.expires_at,'EXPIRED',p.state) AS plan_state,
               p.decided,p.expires_at,f.rating
        FROM ai_agent_trace t JOIN ai_chat_message m ON m.id=t.message_id
        LEFT JOIN ai_chat_feedback f ON f.message_id=t.message_id
        LEFT JOIN ai_agent_execution e ON e.message_id=t.message_id
        LEFT JOIN ai_cart_plan p ON p.id=COALESCE(e.plan_id,t.message_id)
        """;

    @Select(QUERY+" WHERE t.message_id=#{id}")
    Row find(long id,long now);

    @Select("<script>SELECT * FROM ("+QUERY+"""
        <where>
          <if test="id!=null">AND t.message_id=#{id}</if>
          <if test="agent!=null">AND t.agent_id=#{agent}</if>
          <if test="version!=null">AND t.version=#{version}</if>
          <if test="days!=null">AND m.create_time >= DATE_SUB(NOW(),INTERVAL #{days} DAY)</if>
          <if test="result=='DONE'">AND JSON_UNQUOTE(JSON_EXTRACT(t.summary,'$.reason'))='DONE'</if>
          <if test="result=='STOPPED'">AND JSON_UNQUOTE(JSON_EXTRACT(t.summary,'$.reason')) NOT IN ('DONE','CART_REVIEW')</if>
          <if test="result=='CART_REVIEW'">AND JSON_UNQUOTE(JSON_EXTRACT(t.summary,'$.reason'))='CART_REVIEW'</if>
        </where>
        ) runs <if test="plan!=null">WHERE plan_state=#{plan}</if>
        ORDER BY id DESC
        </script>
        """)
    Page<Row> list(Page<Row> page, Long id, Long agent, Integer days, Integer version, String result, String plan, long now);
}
