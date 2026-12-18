package com.yourname.mall.module.knowledge.mapper;

import com.yourname.mall.module.knowledge.entity.KnowledgeDocument;
import com.yourname.mall.module.knowledge.vo.DocumentVO;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.*;

@Mapper
public interface KnowledgeDocumentMapper extends BaseMapper<KnowledgeDocument> {
    record Job(long id, int attempt) {}
    record Source(String filename, byte[] bytes) {}

    @Select("""
        SELECT id,filename,file_size,enabled,status,error_message,char_count,chunk_count,created
        FROM knowledge_document WHERE base_id=#{baseId} ORDER BY id DESC
        """)
    Page<DocumentVO> documents(Page<?> page, @Param("baseId") long baseId);

    @Insert("""
        INSERT INTO knowledge_document(base_id,filename,file_size,source)
        SELECT id,#{doc.filename},#{doc.fileSize},#{doc.source} FROM knowledge_base WHERE id=#{doc.baseId}
        """)
    @Options(useGeneratedKeys=true,keyProperty="doc.id")
    int enqueue(@Param("doc") KnowledgeDocument doc);

    @Select("SELECT COUNT(*) FROM knowledge_document WHERE id=#{id} AND status='READY'")
    int ready(@Param("id") long id);

    @Update("""
        UPDATE knowledge_document SET status='QUEUED',started=NULL,error_message=NULL
        WHERE id=#{id} AND base_id=#{baseId} AND status='READY'
        """)
    int resplit(@Param("id") long id, @Param("baseId") long baseId);

    @Update("UPDATE knowledge_document SET enabled=#{enabled} WHERE id=#{id}")
    int setEnabled(@Param("enabled") boolean enabled, @Param("id") long id);

    @Update("""
        UPDATE knowledge_document SET status='QUEUED',error_message=NULL,started=NULL
        WHERE id=#{id} AND status='FAILED'
        """)
    int retry(@Param("id") long id);

    @Select("""
        SELECT id,attempt FROM knowledge_document
        WHERE status='QUEUED' OR (status IN ('PARSING','SPLITTING') AND started<NOW()-INTERVAL 5 MINUTE)
        ORDER BY id LIMIT 1
        """)
    Job nextJob();

    @Update("""
        UPDATE knowledge_document SET status='PARSING',attempt=attempt+1,started=NOW()
        WHERE id=#{id} AND attempt=#{attempt} AND (status='QUEUED' OR
          (status IN ('PARSING','SPLITTING') AND started<NOW()-INTERVAL 5 MINUTE))
        """)
    int claim(@Param("id") long id, @Param("attempt") int attempt);

    @Select("SELECT filename,source FROM knowledge_document WHERE id=#{id} AND attempt=#{attempt}")
    Source source(@Param("id") long id, @Param("attempt") int attempt);

    @Update("UPDATE knowledge_document SET status='SPLITTING' WHERE id=#{id} AND attempt=#{attempt}")
    int splitting(@Param("id") long id, @Param("attempt") int attempt);

    @Update("""
        UPDATE knowledge_document SET status='READY',char_count=#{chars},chunk_count=#{chunks}
        WHERE id=#{id} AND attempt=#{attempt} AND status='SPLITTING'
        """)
    int complete(@Param("chars") int chars, @Param("chunks") int chunks, @Param("id") long id,
            @Param("attempt") int attempt);

    @Update("""
        UPDATE knowledge_document SET status=IF(chunk_count>0,'READY','FAILED'),error_message=#{reason}
        WHERE id=#{id} AND attempt=#{attempt} AND status IN ('PARSING','SPLITTING')
        """)
    int fail(@Param("reason") String reason, @Param("id") long id, @Param("attempt") int attempt);
}
