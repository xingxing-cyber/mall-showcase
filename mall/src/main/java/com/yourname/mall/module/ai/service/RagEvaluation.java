package com.yourname.mall.module.ai.service;

import com.yourname.mall.module.knowledge.service.KnowledgeIndexService;
import com.yourname.mall.module.knowledge.service.KnowledgeIndexService.Passage;
import com.yourname.mall.module.knowledge.service.KnowledgeRanker;
import com.yourname.mall.module.knowledge.vo.SearchHitVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Pattern;

/** 固定 FAQ 样例的本地检索回放。以独立的文本标注判定覆盖，不依赖上传后的片段编号。 */
@Service
@RequiredArgsConstructor
public class RagEvaluation {
    private final KnowledgeIndexService indexes;
    private static final int LIMIT=3;
    private record Example(String question, String baseline, String expected, List<Pattern> labels) {
        Example(String question,String baseline,String expected,String... patterns) {
            this(question,baseline,expected,Arrays.stream(patterns).map(Pattern::compile).toList());
        }
    }
    private static final String APPLY="提交申请|申请退款.{0,15}原因", DEADLINE="申请入口关闭|收货后未满|签收.{0,9}天内",
            SEND="退货入库|寄回方式", COUPON="有效期.{0,5}不.{0,3}顺延|返还.{0,10}过期";
    // baseline 为同一组输入在 B3 时传给本地 BM25 的词串；不重放外部向量和对话调用。
    private static final String FIRST="买了东西不喜欢怎么办？", FEE="运费谁出？", VOUCHER="退款后优惠券还会回来吗？";
    private static final List<Example> CASES=List.of(
        new Example(FIRST,FIRST,"退款步骤、期限与寄回",APPLY,DEADLINE,SEND),
        new Example("那要寄回去吗？",FIRST+"\n那要寄回去吗？","寄回要求",SEND),
        new Example(FEE,"退货 寄回 运费由谁承担\n"+FEE,"退货运费","运费由谁承担|退货运费"),
        new Example("那我只退其中一件呢？",FEE+"\n那我只退其中一件呢？","部分退款","只退其中一件|部分退款|部分金额"),
        new Example(VOUCHER,VOUCHER,"退款返券",COUPON),
        new Example("如果已经过去了8天呢？",VOUCHER+"\n如果已经过去了8天呢？","收货期限与券有效期",DEADLINE,COUPON),
        new Example("你们商城支持价保30天吗？","你们商城支持价保30天吗？","样例无价保，应无引用")
    );
    public record Result(boolean passed,List<String> sources) {}
    public record Comparison(String question,String expected,Result before,Result after) {}
    public record Report(int passages,List<Comparison> cases) {}

    public Report evaluate(long baseId) {
        var documents=indexes.localPassages(baseId);
        if (documents.isEmpty()) throw ModelSettings.invalid("请先上传并启用已解析的文档");
        List<Comparison> comparisons=new ArrayList<>();
        List<String> recent=new ArrayList<>();
        for (var test : CASES) {
            var plan=RagPlan.plan(test.question,recent);
            var before=search(documents,test.baseline,LIMIT);
            var pools=plan.terms().stream().map(q->search(documents,q,RagPlan.POOL)).toList();
            var after=plan.select(pools,LIMIT);
            comparisons.add(new Comparison(test.question,test.expected,judge(test,before),judge(test,after)));
            recent.add(0,test.question);
        }
        return new Report(documents.size(),comparisons);
    }

    private List<SearchHitVO> search(List<Passage> documents,String query,int limit) {
        var ranker=new KnowledgeRanker(query,false,55);
        for (var p : documents) ranker.add(p.documentId(),p.filename(),p.seq(),p.content(),null);
        return ranker.top(limit);
    }

    private Result judge(Example test,List<SearchHitVO> hits) {
        boolean complete=test.labels.stream().allMatch(p->hits.stream().anyMatch(h->p.matcher(h.content()).find()));
        boolean relevant=hits.stream().allMatch(h->test.labels.stream().anyMatch(p->p.matcher(h.content()).find()));
        return new Result(complete && relevant,hits.stream().map(h->"#"+h.documentId()+" / "+h.seq()).toList());
    }
}
