package com.yourname.mall.module.knowledge.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.ai.service.AiUsage.Scene;
import com.yourname.mall.module.ai.service.EmbeddingService;
import com.yourname.mall.module.knowledge.dto.IndexBuildDTO;
import com.yourname.mall.module.knowledge.dto.KnowledgeSearchDTO;
import com.yourname.mall.module.knowledge.entity.KnowledgeIndex;
import com.yourname.mall.module.knowledge.enums.SearchMode;
import com.yourname.mall.module.knowledge.service.KnowledgeRanker;
import com.yourname.mall.module.knowledge.mapper.KnowledgeBaseMapper;
import com.yourname.mall.module.knowledge.mapper.KnowledgeIndexMapper;
import com.yourname.mall.module.knowledge.mapper.KnowledgeIndexMapper.Document;
import com.yourname.mall.module.knowledge.service.KnowledgeIndexService;
import com.yourname.mall.module.knowledge.vo.IndexStatusVO;
import com.yourname.mall.module.knowledge.vo.SearchHitVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
@RequiredArgsConstructor
public class KnowledgeIndexServiceImpl implements KnowledgeIndexService {
    private final KnowledgeBaseMapper bases;
    private final KnowledgeIndexMapper indexes;
    private final EmbeddingService embeddings;
    private final OperationLog log;
    private final TransactionTemplate tx;

    private static BusinessException invalid(String message) {
        return BusinessException.of(ResultCode.PARAM_ERROR,message);
    }

    // 核对文档 ID、片数、解析轮次及旧索引版本，重新切片后必须再次确认。
    private String snapshot(long baseId, KnowledgeIndex job, List<Document> docs) {
        String version = baseId+":"+(job==null ? 0 : job.id())+":"+docs;
        return UUID.nameUUIDFromBytes(version.getBytes(StandardCharsets.UTF_8)).toString();
    }

    @Override
    @Transactional(readOnly=true)
    public IndexStatusVO status(long baseId) {
        if (bases.selectById(baseId)==null) throw BusinessException.of(ResultCode.NOT_FOUND,"知识库不存在");
        var job = indexes.current(baseId);
        var docs = indexes.eligible(baseId,false);
        int eligible = docs.stream().mapToInt(Document::chunks).sum();
        String snapshot = snapshot(baseId,job,docs);
        if (job==null) return new IndexStatusVO(null,null,null,null,"NONE",null,0,0,0,eligible,0,snapshot,false);
        boolean compatible = true;
        try { embeddings.profile(job.profileId(),job.endpoint(),job.model()); }
        catch (BusinessException e) { compatible = false; }
        return new IndexStatusVO(job.id(),job.profileId(),job.model(),job.endpoint(),job.status(),job.errorMessage(),
                job.total(),job.completed(),job.dimensions(),eligible,indexes.indexed(job.id()),snapshot,compatible);
    }

    @Override
    @Transactional
    public void build(long baseId, IndexBuildDTO input) {
        if (!Objects.equals(indexes.lockBase(baseId),1)) throw invalid("请先启用知识库");
        var job = indexes.current(baseId);
        if (job!=null && job.busy()) throw invalid("索引正在构建，请勿重复提交");
        var docs = indexes.eligible(baseId,true);
        if (!snapshot(baseId,job,docs).equals(input.snapshot())) throw invalid("文档或索引已变化，请刷新后重新确认");
        int total = docs.stream().mapToInt(Document::chunks).sum();
        if (total==0) throw invalid("没有已启用且解析完成的片段");
        if (total>5000) throw invalid("每库最多索引 5000 个片段，请拆分知识库");
        var p = embeddings.profile(input.profileId(),input.endpoint(),input.model());
        indexes.remove(baseId);
        indexes.enqueue(baseId,p.id(),p.endpoint(),p.model(),total);
        long id = indexes.current(baseId).id();
        if (indexes.snapshot(id,docs)!=total) throw invalid("片段已变化，请重新确认");
        log.record("AI 管理","建立向量索引","知识库 #"+baseId+" · 模型 #"+p.id());
    }

    private KnowledgeIndex ready(long baseId, long indexId) {
        var job = indexes.current(baseId);
        if (job==null || job.id()!=indexId || !"READY".equals(job.status()) || indexes.indexed(indexId)==0)
            throw invalid("索引已变化或没有可检索的片段，请检查启停状态并刷新");
        return job;
    }

    @Override
    public List<SearchHitVO> search(long baseId, KnowledgeSearchDTO input) {
        if (input.mode()==SearchMode.KEYWORD) {
            return tx.execute(ignore -> {
                checkLocal(baseId);
                var hits = lexical(baseId,input,null,List.of(input.query())).get(0);
                log.record("AI 管理","知识库关键词检索","知识库 #"+baseId);
                return hits;
            });
        }
        return vectorSearch(baseId,input,List.of(input.query()),false).get(0);
    }

    @Override
    public List<List<SearchHitVO>> retrieve(long baseId, KnowledgeSearchDTO input, List<String> localQueries) {
        // 追问只在本地补充关键词；向量服务只收到本轮买家问题。
        return vectorSearch(baseId,input,localQueries,true);
    }

    private List<List<SearchHitVO>> vectorSearch(long baseId, KnowledgeSearchDTO input, List<String> queries, boolean buyer) {
        var job = ready(baseId,input.indexId());
        var p = embeddings.profile(job.profileId(),job.endpoint(),job.model());
        float[] query = embeddings.embed(p,List.of(input.query().strip()),job.dimensions(),Scene.SEARCH,buyer ? 8 : p.timeoutSeconds())[0];
        // 远程调用不占用数据库连接，返回后在同一读视图复核索引和启停状态。
        return tx.execute(ignore -> {
            ready(baseId,job.id());
            embeddings.profile(job.profileId(),job.endpoint(),job.model());
            var hits = input.mode()==SearchMode.HYBRID ? lexical(baseId,input,query,queries)
                    : List.of(rank(job.id(),query,input.topK(),input.minScore()));
            if (!buyer) log.record("AI 管理","知识库检索测试","知识库 #"+baseId+" · 模型 #"+p.id());
            return hits;
        });
    }

    private void checkLocal(long baseId) {
        var base = bases.selectById(baseId);
        if (base==null || base.getEnabled()!=1) throw invalid("请先启用知识库");
        long size = indexes.eligible(baseId,false).stream().mapToLong(Document::chunks).sum();
        if (size>5000) throw invalid("本地检索最多支持 5000 个片段，请拆分知识库");
    }

    @Override
    @Transactional(readOnly=true)
    public List<Passage> localPassages(long baseId) {
        checkLocal(baseId);
        List<Passage> passages=new ArrayList<>();
        scan(baseId,null,r -> passages.add(new Passage(r.documentId(),r.seq(),r.filename(),r.content())));
        return passages;
    }

    private void scan(long baseId, Long indexId, java.util.function.Consumer<KnowledgeIndexMapper.SearchRow> accept) {
        long doc=0;
        int seq=0;
        while (true) {
            var page=indexes.searchPage(baseId,indexId,doc,seq);
            if (page.isEmpty()) break;
            for (var row : page) {
                doc=row.documentId();
                seq=row.seq();
                accept.accept(row);
            }
        }
    }

    // 各个本地改写独立计算 BM25；同一次请求共享索引扫描、向量和最低相似度过滤。
    private List<List<SearchHitVO>> lexical(long baseId, KnowledgeSearchDTO input, float[] query, List<String> queries) {
        var rankers=queries.stream().map(q -> new KnowledgeRanker(q,query!=null,input.keywordWeight())).toList();
        scan(baseId,query==null ? null : input.indexId(),row -> {
            Double cosine=query==null ? null : similarity(row.embedding(),query);
            if (cosine!=null && cosine<input.minScore()) return;
            for (var ranker : rankers) ranker.add(row.documentId(),row.filename(),row.seq(),row.content(),cosine);
        });
        return rankers.stream().map(r -> r.top(input.topK())).toList();
    }

    private static double similarity(byte[] embedding, float[] query) {
        if (embedding.length!=query.length*Float.BYTES) throw invalid("索引维度异常，请重建");
        var bytes = ByteBuffer.wrap(embedding);
        double score = 0;
        for (float value : query) score += (double)value*bytes.getFloat();
        return Math.min(1,Math.max(-1,score));
    }

    private record Match(long doc, int seq, double score) {}
    private static final Comparator<Match> BEST = Comparator.comparingDouble(Match::score).reversed()
            .thenComparingLong(Match::doc).thenComparingInt(Match::seq);

    // 单位向量点积即余弦相似度。游标分页，仅为入选的 Top K 加载原文。
    private List<SearchHitVO> rank(long id, float[] query, int k, double threshold) {
        var top = new PriorityQueue<>(k,BEST.reversed());
        long doc = 0;
        int seq = 0;
        while (true) {
            var page = indexes.scan(id,doc,seq);
            if (page.isEmpty()) break;
            for (var row : page) {
                doc = row.documentId();
                seq = row.seq();
                double score = similarity(row.embedding(),query);
                if (score<threshold) continue;
                top.add(new Match(doc,seq,score));
                if (top.size()>k) top.poll();
            }
        }
        return top.stream().sorted(BEST).map(hit -> {
            var source = indexes.source(hit.doc(),hit.seq());
            return new SearchHitVO(hit.doc(),source.filename(),hit.seq(),source.content(),hit.score());
        }).toList();
    }
}
