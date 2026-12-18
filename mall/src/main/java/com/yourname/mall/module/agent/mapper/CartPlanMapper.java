package com.yourname.mall.module.agent.mapper;

import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface CartPlanMapper {
    record Row(long id, long displayId, String snapshot, String state, long expiresAt) {}
    String COLUMNS = "SELECT id,display_id,snapshot,state,expires_at FROM ai_cart_plan ";
    String OWNED = COLUMNS + "WHERE id=#{id} AND user_id=#{user}";

    @Select("SELECT agent_id FROM ai_agent_store WHERE agent_id=#{agent} AND version=#{version} FOR SHARE")
    Long exposed(long agent, int version);

    @Insert("""
        INSERT INTO ai_cart_plan(id,display_id,user_id,session_id,agent_id,version,snapshot,expires_at)
        VALUES(#{message},#{message},#{user},#{session},#{agent},#{version},#{snapshot},#{expires})
        """)
    void create(long message, long user, long session, long agent, int version, String snapshot, long expires);

    @Select(OWNED)
    Row find(long id,long user);

    @Select(OWNED + " FOR UPDATE")
    Row lock(long id,long user);

    @Select(COLUMNS + "WHERE session_id=#{session} AND user_id=#{user}")
    List<Row> history(long session,long user);

    @Select(COLUMNS + """
        WHERE display_id=#{last} AND user_id=#{user} AND session_id=#{session}
          AND agent_id=#{agent} AND version=#{version} FOR UPDATE
        """)
    Row previous(long last,long user,long session,long agent,int version);

    @Update("UPDATE ai_cart_plan SET display_id=#{message} WHERE id=#{id}")
    void move(long id,long message);

    @Update("UPDATE ai_cart_plan SET state=#{state},decided=NOW(3) WHERE id=#{id} AND state='PENDING'")
    int finish(long id,String state);

    @Update("UPDATE ai_cart_plan SET state=IF(expires_at<=UNIX_TIMESTAMP(NOW(3))*1000,'EXPIRED','REPLACED'),decided=NOW(3) WHERE session_id=#{session} AND state='PENDING'")
    void replace(long session);

    @Update("UPDATE ai_cart_plan SET state=IF(expires_at<=UNIX_TIMESTAMP(NOW(3))*1000,'EXPIRED','REVOKED'),decided=NOW(3) WHERE agent_id=#{agent} AND state='PENDING'")
    void revoke(long agent);
}
