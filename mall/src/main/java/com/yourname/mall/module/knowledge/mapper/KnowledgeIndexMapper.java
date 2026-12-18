package com.yourname.mall.module.knowledge.mapper;

import com.yourname.mall.module.knowledge.entity.KnowledgeIndex;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface KnowledgeIndexMapper {
    record Document(long id, int chunks, int attempt) {}
    record Piece(long documentId, int seq, String content) {}
    record Vector(long documentId, int seq, byte[] embedding) {}
    record SearchRow(long documentId, int seq, String filename, String content, byte[] embedding) {}
    record Source(String filename, String content) {}

    String FIELDS = "id,base_id,profile_id,endpoint,model,status,total,completed,dimensions,error_message";

    @Select("SELECT enabled FROM knowledge_base WHERE id=#{baseId} FOR UPDATE")
    Integer lockBase(@Param("baseId") long baseId);

    @Select("SELECT " + FIELDS + " FROM knowledge_index WHERE base_id=#{baseId}")
    KnowledgeIndex current(@Param("baseId") long baseId);

    @Select("SELECT " + FIELDS + " FROM knowledge_index WHERE base_id=#{baseId} FOR UPDATE")
    KnowledgeIndex lockCurrent(@Param("baseId") long baseId);

    @Select("""
        <script>
        SELECT id,chunk_count,attempt FROM knowledge_document
        WHERE base_id=#{baseId} AND enabled=1 AND status='READY' ORDER BY id
        <if test="lock">FOR UPDATE</if>
        </script>
        """)
    List<Document> eligible(@Param("baseId") long baseId, @Param("lock") boolean lock);

    @Delete("DELETE FROM knowledge_index WHERE base_id=#{baseId}")
    int remove(@Param("baseId") long baseId);

    @Insert("""
        INSERT INTO knowledge_index(base_id,profile_id,endpoint,model,total)
        VALUES(#{baseId},#{profileId},#{endpoint},#{model},#{total})
        """)
    int enqueue(@Param("baseId") long baseId, @Param("profileId") long profileId,
                @Param("endpoint") String endpoint, @Param("model") String model, @Param("total") int total);

    @Insert("""
        <script>
        INSERT INTO knowledge_vector(index_id,document_id,seq)
        SELECT #{id},document_id,seq FROM knowledge_chunk WHERE document_id IN
        <foreach collection="docs" item="doc" open="(" close=")" separator=",">#{doc.id}</foreach>
        </script>
        """)
    int snapshot(@Param("id") long id, @Param("docs") List<Document> docs);

    @Select("SELECT " + FIELDS + " FROM knowledge_index WHERE status='QUEUED' ORDER BY id LIMIT 1")
    KnowledgeIndex nextJob();

    @Update("UPDATE knowledge_index SET status='RUNNING',heartbeat=NOW() WHERE id=#{id} AND status='QUEUED'")
    int claim(@Param("id") long id);

    @Update("""
        UPDATE knowledge_index SET status='FAILED',error_message='任务中断，请确认后重新建立索引'
        WHERE status='RUNNING' AND heartbeat<NOW()-INTERVAL 3 MINUTE
        """)
    int expire();

    String ACTIVE = """
        FROM knowledge_vector v JOIN knowledge_index i ON i.id=v.index_id
        JOIN knowledge_base b ON b.id=i.base_id
        JOIN knowledge_document d ON d.id=v.document_id AND d.base_id=b.id
        WHERE i.id=#{id} AND b.enabled=1 AND d.enabled=1 AND d.status='READY'
        """;

    @Select("SELECT COUNT(*) " + ACTIVE + " AND v.embedding IS NOT NULL")
    int indexed(@Param("id") long id);

    @Select("""
        SELECT v.document_id,v.seq,c.content FROM knowledge_vector v
        JOIN knowledge_chunk c ON c.document_id=v.document_id AND c.seq=v.seq
        JOIN knowledge_index i ON i.id=v.index_id JOIN knowledge_base b ON b.id=i.base_id
        JOIN knowledge_document d ON d.id=v.document_id AND d.base_id=b.id
        WHERE i.id=#{id} AND i.status='RUNNING' AND b.enabled=1 AND d.enabled=1 AND d.status='READY'
          AND v.embedding IS NULL AND (v.document_id>#{doc} OR (v.document_id=#{doc} AND v.seq>#{seq}))
        ORDER BY v.document_id,v.seq LIMIT 8
        """)
    List<Piece> batch(@Param("id") long id, @Param("doc") long doc, @Param("seq") int seq);

    @Update("""
        UPDATE knowledge_index SET completed=#{completed},dimensions=#{dim},heartbeat=NOW(),
          status=IF(total=#{completed},'READY','RUNNING') WHERE id=#{id} AND status='RUNNING'
        """)
    int advance(@Param("id") long id, @Param("completed") int completed, @Param("dim") int dim);

    @Update("""
        UPDATE knowledge_vector SET embedding=#{bytes}
        WHERE index_id=#{id} AND document_id=#{doc} AND seq=#{seq} AND embedding IS NULL
        """)
    int store(@Param("id") long id, @Param("doc") long doc, @Param("seq") int seq, @Param("bytes") byte[] bytes);

    @Update("UPDATE knowledge_index SET status='FAILED',error_message=#{reason} WHERE id=#{id} AND status='RUNNING'")
    int fail(@Param("id") long id, @Param("reason") String reason);

    @Select("SELECT v.document_id,v.seq,v.embedding " + ACTIVE + """
          AND i.status='READY' AND v.embedding IS NOT NULL
          AND (v.document_id>#{doc} OR (v.document_id=#{doc} AND v.seq>#{seq}))
        ORDER BY v.document_id,v.seq LIMIT 128
        """)
    List<Vector> scan(@Param("id") long id, @Param("doc") long doc, @Param("seq") int seq);

    @Select("""
        SELECT d.filename,c.content FROM knowledge_chunk c JOIN knowledge_document d ON d.id=c.document_id
        WHERE d.id=#{doc} AND c.seq=#{seq} AND d.enabled=1 AND d.status='READY'
        """)
    Source source(@Param("doc") long doc, @Param("seq") int seq);

    // 关键词模式只读本库已启用的正文，不依赖向量任务；混合模式只读已确认并成功建索引的片段。
    @Select("""
        <script>
        SELECT c.document_id,c.seq,d.filename,c.content,
          <choose><when test="indexId!=null">v.embedding</when><otherwise>NULL</otherwise></choose> AS embedding
        FROM knowledge_document d JOIN knowledge_base b ON b.id=d.base_id
        JOIN knowledge_chunk c ON c.document_id=d.id
        <if test="indexId!=null">
          JOIN knowledge_index i ON i.base_id=b.id AND i.id=#{indexId} AND i.status='READY'
          JOIN knowledge_vector v ON v.index_id=i.id AND v.document_id=c.document_id
            AND v.seq=c.seq AND v.embedding IS NOT NULL
        </if>
        WHERE b.id=#{baseId} AND b.enabled=1 AND d.enabled=1 AND d.status='READY'
          AND (d.id&gt;#{doc} OR (d.id=#{doc} AND c.seq&gt;#{seq}))
        ORDER BY d.id,c.seq LIMIT 128
        </script>
        """)
    List<SearchRow> searchPage(@Param("baseId") long baseId, @Param("indexId") Long indexId,
                               @Param("doc") long doc, @Param("seq") int seq);
}
