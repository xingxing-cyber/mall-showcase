package com.yourname.mall.module.ai.mapper;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Mapper
public interface AiUsageMapper {
    @Select("""
        SELECT rating,COUNT(*) AS votes FROM ai_chat_feedback
        WHERE updated >= CURDATE() - INTERVAL 6 DAY GROUP BY rating ORDER BY votes DESC,rating
        """)
    List<Map<String,Object>> feedback();

    @Insert("""
        INSERT INTO ai_invocation(profile_id,label,model,scene,outcome,elapsed_ms,input_tokens,output_tokens,total_tokens,cost)
        VALUES(#{profileId},#{label},#{model},#{scene},#{outcome},#{elapsedMs},#{inputTokens},#{outputTokens},#{totalTokens},#{cost})
        """)
    int record(@Param("profileId") long profileId, @Param("label") String label, @Param("model") String model,
            @Param("scene") String scene, @Param("outcome") String outcome, @Param("elapsedMs") long elapsedMs,
            @Param("inputTokens") Integer inputTokens, @Param("outputTokens") Integer outputTokens,
            @Param("totalTokens") Integer totalTokens, @Param("cost") BigDecimal cost);

    @Select("""
        SELECT COUNT(*) AS calls,COUNT(IF(outcome='SUCCESS',1,NULL)) AS successes,
            SUM(total_tokens) AS tokens,COUNT(total_tokens) AS measured,SUM(cost) AS cost,COUNT(cost) AS priced,
            ROUND(AVG(elapsed_ms)) AS avgMs FROM ai_invocation WHERE created>=CURRENT_DATE AND (scene='TEST')=#{tests} AND (scene IN ('INDEX','SEARCH'))=#{knowledge}
        """)
    Map<String,Object> today(@Param("tests") boolean tests, @Param("knowledge") boolean knowledge);

    @Select("""
        WITH RECURSIVE days AS (SELECT CURRENT_DATE AS d UNION ALL SELECT d-INTERVAL 1 DAY FROM days
            WHERE d>CURRENT_DATE-INTERVAL 6 DAY)
        SELECT DATE_FORMAT(d,'%Y-%m-%d') AS day,COUNT(id) AS calls,COUNT(IF(outcome='SUCCESS',1,NULL)) AS successes
        FROM days LEFT JOIN ai_invocation ON created>=d AND created<d+INTERVAL 1 DAY AND (scene='TEST')=#{tests} AND (scene IN ('INDEX','SEARCH'))=#{knowledge} GROUP BY d ORDER BY d
        """)
    List<Map<String,Object>> trend(@Param("tests") boolean tests, @Param("knowledge") boolean knowledge);

    @Select("""
        SELECT profile_id AS profileId,model,COUNT(*) AS calls FROM ai_invocation
        WHERE created>=CURRENT_DATE-INTERVAL 6 DAY AND (scene='TEST')=#{tests} AND (scene IN ('INDEX','SEARCH'))=#{knowledge} GROUP BY profile_id,model ORDER BY calls DESC,profile_id
        """)
    List<Map<String,Object>> models(@Param("tests") boolean tests, @Param("knowledge") boolean knowledge);

    @Select("""
        SELECT id,profile_id AS profileId,label,model,scene,outcome,elapsed_ms AS elapsedMs,
               input_tokens AS inputTokens,output_tokens AS outputTokens,total_tokens AS totalTokens,cost,created
        FROM ai_invocation WHERE (scene='TEST')=#{tests} AND (scene IN ('INDEX','SEARCH'))=#{knowledge} AND (#{outcome} IS NULL OR outcome=#{outcome})
        ORDER BY id DESC
        """)
    Page<Map<String,Object>> records(Page<?> page, @Param("tests") boolean tests, @Param("knowledge") boolean knowledge, @Param("outcome") String outcome);
}

