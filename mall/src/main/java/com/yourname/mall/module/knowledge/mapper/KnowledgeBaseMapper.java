package com.yourname.mall.module.knowledge.mapper;

import com.yourname.mall.module.knowledge.entity.KnowledgeBase;
import com.yourname.mall.module.knowledge.vo.KnowledgeBaseVO;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface KnowledgeBaseMapper extends BaseMapper<KnowledgeBase> {
    @Select("""
        SELECT b.id,b.name,b.description,b.enabled,COUNT(d.id) AS documentCount,
          COALESCE(SUM(d.chunk_count),0) AS chunkCount,
          COALESCE(SUM(d.status IN ('QUEUED','PARSING','SPLITTING')),0) AS pending
        FROM knowledge_base b LEFT JOIN knowledge_document d ON d.base_id=b.id
        GROUP BY b.id ORDER BY b.id DESC
        """)
    List<KnowledgeBaseVO> summaries();
}
