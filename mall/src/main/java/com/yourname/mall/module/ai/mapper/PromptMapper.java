package com.yourname.mall.module.ai.mapper;

import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Map;

@Mapper
public interface PromptMapper {
    @Select("SELECT content FROM ai_prompt ORDER BY id DESC LIMIT 1")
    List<String> active();

    @Select("SELECT id,content,created FROM ai_prompt ORDER BY id DESC LIMIT 20")
    List<Map<String,Object>> history();

    @Select("SELECT id FROM ai_routing WHERE id=1 FOR UPDATE")
    Long lockRouting();

    @Select("SELECT COALESCE(MAX(id),0) FROM ai_prompt")
    Long latest();

    @Insert("INSERT INTO ai_prompt(content) VALUES(#{content})")
    int publish(@Param("content") String content);

    @Select("SELECT LAST_INSERT_ID()")
    Long lastId();
}
