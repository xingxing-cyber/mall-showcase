package com.yourname.mall.module.ai.mapper;

import com.yourname.mall.module.ai.dto.RagSettings;
import org.apache.ibatis.annotations.*;
import java.util.List;
import java.util.Map;

@Mapper
public interface RagMapper {
    @Select("SELECT enabled,base_id,index_id,top_k,min_score,keyword_weight,version FROM ai_rag_config WHERE id=1")
    RagSettings settings();

    @Update("""
        UPDATE ai_rag_config SET enabled=#{enabled},base_id=#{baseId},index_id=#{indexId},
          top_k=#{topK},min_score=#{minScore},keyword_weight=#{keywordWeight},version=version+1
        WHERE id=1 AND version=#{version}
        """)
    int save(RagSettings config);

    @Insert("""
        INSERT INTO ai_rag_log(base_id,index_id,outcome,follow_up,hit_count,matches_text,min_score,elapsed_ms)
        VALUES(#{cfg.baseId},#{cfg.indexId},#{outcome},#{follow},#{hits},#{matches},#{cfg.minScore},#{ms})
        """)
    int record(@Param("cfg") RagSettings cfg, @Param("outcome") String outcome, @Param("follow") boolean follow,
               @Param("hits") int hits, @Param("matches") String matches, @Param("ms") long ms);

    @Select("""
        SELECT l.id,l.created,l.base_id AS baseId,b.name AS baseName,l.index_id AS indexId,l.outcome,
          l.follow_up AS followUp,l.hit_count AS hitCount,l.matches_text AS matchInfo,
          l.min_score AS minScore,l.elapsed_ms AS elapsedMs
        FROM ai_rag_log l LEFT JOIN knowledge_base b ON b.id=l.base_id ORDER BY l.id DESC LIMIT 50
        """)
    List<Map<String,Object>> recent();
}
