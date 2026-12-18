package com.yourname.mall.module.knowledge.service;

import com.yourname.mall.module.knowledge.vo.SearchHitVO;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import java.util.function.Consumer;

/** 单次检索的 BM25 统计，不在不同知识库或请求间缓存正文。 */
public final class KnowledgeRanker {
    private static final double K1 = 1.2, B = 0.75;
    private static final Pattern WORD = Pattern.compile("\\p{IsHan}+|[\\p{L}&&[^\\p{IsHan}]]+|\\p{N}+");
    private static final Pattern FILLER = Pattern.compile("怎么办|怎么|为什么|什么|如何|请问|能不能|可以|我的|买了|东西");
    private static final Pattern SPACE = Pattern.compile("\\s+",Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern QUESTION = Pattern.compile("(?m)^(?:\\*\\*([^*\\n]{1,180}[？?])\\*\\*|(?:[Qq]|问)\\s*[:：]([^\\n]+)|(?:#{1,6} )?([^\\n]{2,120}[？?])$)");
    private record Intent(Pattern trigger, String expansion) {
        Intent(String trigger, String expansion) { this(Pattern.compile(trigger),expansion); }
    }
    // 只扩展本地检索词，不改变发往向量模型的问题，也不硬编码文档 ID 或答案。
    private static final List<Intent> INTENTS = List.of(
            new Intent("不喜欢|不满意|不合适|不合身|买错了|想退|能退吗|退掉|退货流程", "申请退款 整单退款 退款条件 退货"),
            new Intent("退钱|退回钱|退款到账", "退款 金额 进度"),
            new Intent("快递.*哪|物流.*查|查.*物流|包裹.*哪|运单号", "快递 物流 运单号"),
            new Intent("金卡|银卡|升级会员|会员升级", "升级会员 成长值"),
            new Intent("积分.*(钱|抵|花|用)|抵扣积分", "积分抵 抵扣 抵多少钱"),
            new Intent("自动取消|超时没付|付款期限|支付超时", "付款 取消 超时 倒计时"),
            new Intent("地址.*(错|改)|改地址|改收货地址", "地址写错 改地址簿"),
            new Intent("邮费|包邮|配送费", "运费")
    );

    private final Map<String,Integer> terms = new LinkedHashMap<>();
    private final int[] frequency;
    private final List<Candidate> candidates = new ArrayList<>();
    private final Set<String> seen = new HashSet<>();
    private int totalLength;
    private final boolean hybrid;
    private final double keywordWeight;

    private record Candidate(long doc, String filename, int seq, String content, Double similarity,
                             int length, int[] counts) {}

    public KnowledgeRanker(String query, boolean hybrid, int weight) {
        this.hybrid = hybrid;
        keywordWeight = weight/100.0;
        String text = normalize(query);
        Consumer<String> add = term -> terms.putIfAbsent(term,terms.size());
        tokenize(FILLER.matcher(text).replaceAll(" "),add);
        for (var intent : INTENTS) {
            if (intent.trigger.matcher(text).find()) tokenize(intent.expansion,add);
        }
        frequency = new int[terms.size()];
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    // 连续汉字按相邻双字切词，英文和数字按词匹配，不要求服务器安装分词插件。
    private static int tokenize(String text, Consumer<String> accept) {
        int count=0;
        var words = WORD.matcher(text);
        while (words.find()) {
            String word = words.group();
            if (Character.UnicodeScript.of(word.codePointAt(0))==Character.UnicodeScript.HAN) {
                int prev = 0;
                for (int i=word.offsetByCodePoints(0,1); i<word.length();) {
                    int next = word.offsetByCodePoints(i,1);
                    accept.accept(word.substring(prev,next));
                    count++;
                    prev=i;
                    i=next;
                }
            } else {
                accept.accept(word);
                count++;
            }
        }
        return count;
    }

    public void add(long doc, String filename, int seq, String content, Double similarity) {
        String normalized = normalize(content);
        if (!seen.add(SPACE.matcher(normalized).replaceAll(" ").strip())) return;
        int[] counts = new int[terms.size()];
        Consumer<String> match = token -> {
            Integer i = terms.get(token);
            if (i!=null) counts[i]++;
        };
        int length = Math.max(1,tokenize(normalized,match));
        // 问题本身比答案中顺带出现的关键词更有区分度。
        var questions = QUESTION.matcher(normalized);
        while (questions.find()) tokenize(questions.group(),match);
        for (int i=0;i<counts.length;i++) if (counts[i]>0) frequency[i]++;
        totalLength += length;
        candidates.add(new Candidate(doc,filename,seq,content,similarity,length,counts));
    }

    private double bm25(Candidate item) {
        int n = candidates.size();
        double norm = K1*(1-B+B*item.length*n/(double)totalLength);
        double score = 0;
        for (int i=0;i<frequency.length;i++) {
            int tf = item.counts[i];
            if (tf==0) continue;
            double idf = Math.log1p((n-frequency[i]+0.5)/(frequency[i]+0.5));
            score += idf*tf*(K1+1)/(tf+norm);
        }
        return score;
    }

    public List<SearchHitVO> top(int k) {
        var result = new ArrayList<SearchHitVO>();
        double[] lexical = candidates.stream().mapToDouble(this::bm25).toArray();
        double max = Arrays.stream(lexical).max().orElse(0);
        for (int i=0;i<candidates.size();i++) {
            var c = candidates.get(i);
            double score = lexical[i];
            if (hybrid) {
                score = max==0 ? c.similarity : keywordWeight*(score/max)+(1-keywordWeight)*c.similarity;
            } else if (score==0) continue;
            result.add(new SearchHitVO(c.doc,c.filename,c.seq,c.content,score,c.similarity,lexical[i]));
        }
        return result.stream().sorted(Comparator.comparingDouble(SearchHitVO::score).reversed()
                .thenComparingLong(SearchHitVO::documentId).thenComparingInt(SearchHitVO::seq)).limit(k).toList();
    }
}

