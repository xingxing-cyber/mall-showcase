package com.yourname.mall.module.ai.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface ChatHistoryMapper {
    record TraceRow(long messageId, String summary) {}

    @Insert("INSERT INTO ai_agent_trace(message_id,agent_id,version,summary) VALUES(#{message},#{agent},#{version},#{summary})")
    void trace(@Param("message") long message, @Param("agent") long agent, @Param("version") int version, @Param("summary") String summary);

    @Select("""
        SELECT t.message_id,t.summary FROM ai_agent_trace t JOIN ai_chat_message m ON m.id=t.message_id
        WHERE m.session_id=#{id}
        """)
    List<TraceRow> traces(long id);

    @Select("""
        SELECT q.content FROM ai_chat_message q JOIN ai_chat_message a ON a.session_id=q.session_id AND a.id=(
          SELECT MIN(next.id) FROM ai_chat_message next WHERE next.session_id=q.session_id AND next.id>q.id)
        JOIN ai_agent_trace t ON t.message_id=a.id
        WHERE q.session_id=#{session} AND q.role='agent_user' AND JSON_UNQUOTE(JSON_EXTRACT(t.summary,'$.reason'))!='CART_REVIEW' AND t.agent_id=#{agent} AND t.version=#{version}
        ORDER BY q.id DESC LIMIT 4
        """)
    List<String> agentQuestions(@Param("session") long session, @Param("agent") long agent, @Param("version") int version);

    record HistoryRow(String role, String content) {}

    @Select("""
        SELECT session_key AS sessionKey,title,update_time AS updateTime FROM ai_chat_session
        WHERE user_id=#{userId} AND deleted=0 ORDER BY update_time DESC,id DESC LIMIT 100
        """)
    List<Map<String,Object>> sessions(@Param("userId") long userId);

    @Select("SELECT id FROM ai_chat_session WHERE user_id=#{userId} AND session_key=#{key} AND deleted=0")
    List<Long> ownedId(@Param("userId") long userId, @Param("key") String key);

    @Select("""
        SELECT m.id AS messageId,f.rating AS feedback,CASE role WHEN 'order_user' THEN 'user' WHEN 'order_assistant' THEN 'assistant' WHEN 'agent_user' THEN 'user' WHEN 'agent_assistant' THEN 'assistant' ELSE role END AS role,
               content,token_count AS tokenCount,create_time AS createTime
        FROM ai_chat_message m LEFT JOIN ai_chat_feedback f ON f.message_id=m.id WHERE session_id=#{sessionId} ORDER BY m.id
        """)
    List<Map<String,Object>> messages(@Param("sessionId") long sessionId);

    @Select("""
        SELECT COUNT(*) FROM ai_chat_message m JOIN ai_chat_session s ON m.session_id=s.id
        WHERE m.id=#{message} AND m.role IN ('assistant','order_assistant','agent_assistant') AND s.user_id=#{uid} AND s.deleted=0
        """)
    int ownedReply(@Param("uid") long uid, @Param("message") long message);

    @Insert("""
        INSERT INTO ai_chat_feedback(message_id,rating) VALUES(#{message},#{rating})
        ON DUPLICATE KEY UPDATE rating=#{rating},updated=NOW()
        """)
    void rate(@Param("message") long message, @Param("rating") String rating);

    @Insert("INSERT INTO ai_chat_session(user_id,session_key,title) VALUES(#{userId},#{key},#{title})")
    int createSession(@Param("userId") long userId, @Param("key") String key, @Param("title") String title);

    @Update("UPDATE ai_chat_session SET update_time=NOW() WHERE id=#{id} AND user_id=#{userId}")
    int touch(@Param("id") long id, @Param("userId") long userId);

    @Insert("""
        INSERT INTO ai_chat_message(session_id,role,content,token_count)
        VALUES (#{id},#{questionRole},#{question},0),(#{id},#{answerRole},#{answer},#{tokens})
        """)
    int appendPair(@Param("id") long id, @Param("questionRole") String questionRole,
            @Param("question") String question, @Param("answerRole") String answerRole,
            @Param("answer") String answer, @Param("tokens") int tokens);

    // 同一会话在写问答之前已通过 touch 或创建操作持有行锁。
    @Select("SELECT id FROM ai_chat_message WHERE session_id=#{session} ORDER BY id DESC LIMIT 1")
    long lastAnswer(@Param("session") long session);

    @Insert("""
        INSERT INTO ai_chat_source(message_id,position_no,index_id,document_id,seq)
        SELECT #{message},#{position},v.index_id,v.document_id,v.seq
        FROM knowledge_vector v JOIN ai_rag_config r ON r.index_id=v.index_id AND r.enabled=1
        JOIN knowledge_base b ON b.id=r.base_id AND b.enabled=1
        JOIN knowledge_document d ON d.base_id=b.id AND d.id=v.document_id AND d.enabled=1 AND d.status='READY'
        WHERE v.index_id=#{idx} AND v.document_id=#{doc} AND v.seq=#{seq} AND v.embedding IS NOT NULL
        """)
    int cite(@Param("message") long message, @Param("position") int position, @Param("idx") long indexId,
             @Param("doc") long doc, @Param("seq") int seq);

    record SourceRow(long messageId, String filename, int seq, String content) {}

    @Select("""
        <script>
        SELECT s.message_id,d.filename,s.seq,c.content FROM ai_chat_message m
        JOIN ai_chat_source s ON s.message_id=m.id
        JOIN ai_rag_config r ON r.index_id=s.index_id AND r.enabled=1
        JOIN knowledge_base b ON b.id=r.base_id AND b.enabled=1
        JOIN knowledge_document d ON d.base_id=b.id AND d.id=s.document_id AND d.enabled=1 AND d.status='READY'
        JOIN knowledge_chunk c ON c.document_id=d.id AND c.seq=s.seq
        WHERE m.session_id=#{session}
        <if test="message!=null">AND m.id=#{message}</if>
        ORDER BY s.message_id,s.position_no
        </script>
        """)
    List<SourceRow> sources(@Param("session") long session, @Param("message") Long message);

    @Select("""
        SELECT role,content FROM ai_chat_message WHERE session_id=#{sessionId} AND role IN ('user','assistant') ORDER BY id DESC LIMIT 20
        """)
    List<HistoryRow> context(@Param("sessionId") long sessionId);
}
