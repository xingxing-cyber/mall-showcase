package com.yourname.mall.module.knowledge.service;

import com.yourname.mall.module.knowledge.entity.KnowledgeChunk;
import com.yourname.mall.module.knowledge.mapper.KnowledgeChunkMapper;
import com.yourname.mall.module.knowledge.mapper.KnowledgeDocumentMapper;
import com.yourname.mall.module.knowledge.parser.DocumentParser;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;

@Service
@RequiredArgsConstructor
@Slf4j
public class KnowledgeParseService {
    private final KnowledgeDocumentMapper documents;
    private final KnowledgeChunkMapper chunks;
    private final TransactionTemplate tx;

    // 领取时检查版本；文档被删除或被新任务接管后，旧任务不得再提交。
    public void processNext() {
        var job = documents.nextJob();
        if (job==null || documents.claim(job.id(),job.attempt())==0) return;
        process(job.id(),job.attempt()+1);
    }

    private void process(long id, int attempt) {
        try {
            var file = documents.source(id,attempt);
            if (file==null) return;
            String text = DocumentParser.parse(file.filename(),file.bytes());
            if (documents.splitting(id,attempt)==0) return;
            var pieces = DocumentParser.split(text);
            var rows = new ArrayList<KnowledgeChunk>(pieces.size());
            for (int i=0; i<pieces.size(); i++) rows.add(new KnowledgeChunk(id,i+1,pieces.get(i)));
            // 只在发布片段时开启事务，解析和切片都不长期占用连接。
            tx.executeWithoutResult(ignore -> {
                if (documents.complete(text.codePointCount(0,text.length()),rows.size(),id,attempt)==0) return;
                // 重新切片成功后原子替换；内容相同则保留向量，失败回滚后旧片段仍可用。
                var previous = chunks.contents(id);
                if (pieces.equals(previous)) return;
                if (!previous.isEmpty()) chunks.clear(id);
                for (int i=0; i<rows.size(); i+=200) {
                    chunks.insertBatch(rows.subList(i,Math.min(i+200,rows.size())));
                }
            });
        } catch (Exception | StackOverflowError e) {
            String reason = "文档处理异常，请重试或拆分后上传";
            if (e instanceof DocumentParser.InvalidDocument) reason = e.getMessage();
            else log.warn("知识文档 #{} 处理异常：{}",id,e.getClass().getSimpleName());
            documents.fail(reason,id,attempt);
        }
    }
}
