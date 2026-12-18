package com.yourname.mall.module.knowledge.mapper;

import com.yourname.mall.module.knowledge.entity.KnowledgeChunk;
import com.yourname.mall.module.knowledge.vo.ChunkVO;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface KnowledgeChunkMapper {
    @Select("SELECT seq,content FROM knowledge_chunk WHERE document_id=#{id} ORDER BY seq")
    Page<ChunkVO> chunks(Page<?> page, @Param("id") long id);

    @Select("SELECT content FROM knowledge_chunk WHERE document_id=#{id} ORDER BY seq")
    List<String> contents(@Param("id") long id);

    @Delete("DELETE FROM knowledge_chunk WHERE document_id=#{id}")
    int clear(@Param("id") long id);

    @Insert("""
        <script>
        INSERT INTO knowledge_chunk(document_id,seq,content) VALUES
        <foreach collection="rows" item="row" separator=",">
          (#{row.documentId},#{row.seq},#{row.content})
        </foreach>
        </script>
        """)
    int insertBatch(@Param("rows") List<KnowledgeChunk> rows);
}
