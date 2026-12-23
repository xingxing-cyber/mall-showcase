package com.yourname.mall.module.knowledge.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.exception.GuardException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.ai.service.AiUsage.Scene;
import com.yourname.mall.module.ai.service.EmbeddingService;
import com.yourname.mall.module.knowledge.entity.KnowledgeIndex;
import com.yourname.mall.module.knowledge.mapper.KnowledgeIndexMapper;
import com.yourname.mall.module.knowledge.mapper.KnowledgeIndexMapper.Piece;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.ByteBuffer;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class KnowledgeIndexWorker {
    private final KnowledgeIndexMapper indexes;
    private final EmbeddingService embeddings;
    private final TransactionTemplate tx;

    public void processNext() {
        // 中断时不自动重发可能已经计费的批次，交由管理员确认。
        indexes.expire();
        var job = indexes.nextJob();
        if (job==null || indexes.claim(job.id())==0) return;
        try {
            process(job);
        } catch (GuardException e) {
            indexes.fail(job.id(),e.code==ResultCode.AI_DAILY_LIMIT ? "商城模型调用额度已用完，请在北京时间零点后重新构建" : "无法核对模型额度，请稍后重新构建");
        } catch (BusinessException e) {
            indexes.fail(job.id(),e.getMessage());
        } catch (RuntimeException e) {
            log.warn("向量索引 #{} 处理异常：{}",job.id(),e.getClass().getSimpleName());
            indexes.fail(job.id(),"构建失败，请检查文档状态后重试");
        }
    }

    private void process(KnowledgeIndex job) {
        long doc = 0;
        int seq = 0, completed = 0, dimensions = 0;
        while (completed<job.total() && !Thread.currentThread().isInterrupted()) {
            var pieces = indexes.batch(job.id(),doc,seq);
            if (pieces.isEmpty()) throw changed();
            var p = embeddings.profile(job.profileId(),job.endpoint(),job.model());
            var vectors = embeddings.embed(p,pieces.stream().map(Piece::content).toList(),dimensions,Scene.INDEX);
            dimensions = vectors[0].length;
            completed += pieces.size();
            save(job,pieces,vectors,completed);
            var last = pieces.get(pieces.size()-1);
            doc = last.documentId();
            seq = last.seq();
        }
    }

    private void save(KnowledgeIndex job, List<Piece> pieces, float[][] vectors, int completed) {
        tx.executeWithoutResult(ignore -> {
            if (indexes.advance(job.id(),completed,vectors[0].length)==0) throw changed();
            for (int i=0; i<pieces.size(); i++) {
                var piece = pieces.get(i);
                var buffer = ByteBuffer.allocate(vectors[i].length*Float.BYTES);
                buffer.asFloatBuffer().put(vectors[i]);
                if (indexes.store(job.id(),piece.documentId(),piece.seq(),buffer.array())!=1) throw changed();
            }
            if (completed==job.total()) {
                embeddings.profile(job.profileId(),job.endpoint(),job.model());
                if (indexes.indexed(job.id())!=completed) throw changed();
            }
        });
    }

    private BusinessException changed() {
        return BusinessException.of(ResultCode.PARAM_ERROR,"知识库或文档状态已变化，请重新建立索引");
    }
}
