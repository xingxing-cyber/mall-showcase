package com.yourname.mall.module.agent.mapper;

import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AgentMapper {
    record Row(long id, String draft, long revision, int published, boolean enabled, String active, boolean exposed) {}
    record Version(int version, String config, Integer restoredFrom, LocalDateTime created) {}

    String ROW = """
        SELECT a.id,a.draft,a.revision,a.published,a.enabled,v.config AS active,EXISTS(SELECT 1 FROM ai_agent_store s WHERE s.agent_id=a.id AND s.version=a.published) AS exposed
        FROM ai_agent a LEFT JOIN ai_agent_version v ON v.agent_id=a.id AND v.version=a.published
        WHERE a.deleted=0
        """;

    @Select(ROW + " ORDER BY a.updated DESC,a.id DESC")
    List<Row> list();

    @Select(ROW + " AND a.id=#{id}")
    Row find(long id);

    @Select(ROW + " AND a.id=#{id} FOR UPDATE")
    Row lock(long id);

    @Insert("INSERT INTO ai_agent_store(agent_id,version) VALUES(#{id},#{version})")
    void expose(@Param("id") long id, @Param("version") int version);

    @Delete("DELETE FROM ai_agent_store WHERE agent_id=#{id}")
    void withdraw(long id);

    @Select(ROW + " AND a.enabled=1 AND EXISTS(SELECT 1 FROM ai_agent_store s WHERE s.agent_id=a.id AND s.version=a.published) ORDER BY a.id")
    List<Row> storefront();

    @Insert("INSERT INTO ai_agent(draft) VALUES(#{draft})")
    void create(String draft);

    @Select("SELECT LAST_INSERT_ID()")
    long lastId();

    // All mutations follow lock(id) + revision check in the same transaction.
    @Update("""
        UPDATE ai_agent SET draft=#{draft},published=#{published},enabled=#{enabled},
          deleted=#{deleted},revision=revision+1 WHERE id=#{id}
        """)
    void update(@Param("id") long id, @Param("draft") String draft, @Param("published") int published,
                @Param("enabled") boolean enabled, @Param("deleted") boolean deleted);

    @Insert("""
        INSERT INTO ai_agent_version(agent_id,version,config,restored_from)
        VALUES(#{id},#{version},#{config},#{from})
        """)
    void publish(@Param("id") long id, @Param("version") int version,
                 @Param("config") String config, @Param("from") Integer from);

    @Select("SELECT config FROM ai_agent_version WHERE agent_id=#{id} AND version=#{version}")
    String snapshot(@Param("id") long id, @Param("version") int version);

    @Select("""
        SELECT version,config,restored_from,created FROM ai_agent_version
        WHERE agent_id=#{id} AND version<#{before} ORDER BY version DESC LIMIT 10
        """)
    List<Version> history(@Param("id") long id, @Param("before") long before);

    @Select("SELECT name FROM knowledge_base WHERE id=#{id} AND enabled=1")
    String baseName(long id);
}
