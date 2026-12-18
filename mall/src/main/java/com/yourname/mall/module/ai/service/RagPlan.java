package com.yourname.mall.module.ai.service;

import com.yourname.mall.module.knowledge.vo.SearchHitVO;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** 客服专用检索计划。话题只描述要查什么，不包含天数、退款结论或特定文档编号。 */
record RagPlan(List<Focus> focuses, boolean followUp, boolean ambiguous) {
    static final int HISTORY = 6;
    static final int POOL = 10;
    static final int MAX_FOCUSES = 3;

    enum Topic {
        APPLY("申请退款", "怎么申请退款 整单退款 提交申请", "退款|退货", "申请退款|退款申请|退款流程|提交申请"),
        PARTIAL("部分退款", "只退其中一件 部分退款 整单退款", "退款|退货|退一件", "只退|部分|单件|整单|其中一件|单独退"),
        DEADLINE("收货后退款期限", "确认收货后还能退款吗 退款申请期限 申请入口", "退款|退货|售后", "确认收货|收货后|签收后|签收之日", "天|日内|期限|时限|截止|过期"),
        SEND_BACK("退货寄回", "发货后退款 寄回商品 退货地址 入库", "退货|退款|退回", "寄回|寄还|退回商品|退回货物|退货地址"),
        RETURN_FEE("退货运费", "退货 寄回 运费由谁承担", "退货|寄回|寄还|退回商品|退换货|退件", "运费|邮费|快递费|邮资|寄回费用"),
        SHIPPING("下单运费", "运费怎么收 结算 配送费 邮费", "运费|邮费|配送费", "结算|每单|包邮|计费|收取|运费标准"),
        COUPON("退券规则", "退款成功 优惠券 返还 有效期 过期", "优惠券|用券|代金券|退券", "退款|退货|退回|返还"),
        EXPIRY("券有效期", "优惠券过期 有效期 退款返还", "优惠券|代金券|用券|退券", "有效期|过期|失效|到期"),
        PRICE("价保政策", "价保 保价 价格保护 降价补差价", "价保|保价|价格保护|补差价|退差价"),
        GENERAL("通用检索", "");

        final String label, expansion;
        final List<Pattern> anchors;
        Topic(String label, String expansion, String... anchors) {
            this.label=label;
            this.expansion=expansion;
            this.anchors=Arrays.stream(anchors).map(Pattern::compile).toList();
        }
    }
    record Focus(Topic topic, String terms) {}
    private static final Pattern POLICY = Pattern.compile("价保|保价|价格保护|差价|寄回|寄还|只退|退款|退货|换货|退钱|售后|不喜欢|不满意|不合适|不合身|买错|想退|能退|保修|运费|包邮|邮费|积分|优惠券|会员|发票|地址|支付|付款|取消|收货|配送|发货|物流|快递|评价|找回密码|签到|领券|用券|金卡|银卡|成长值|下单|购物车|足迹|收藏|消息中心|改密|昵称|头像|余额|折扣|优惠码|保质期");
    private static final Pattern REFUND = Pattern.compile("退款|退货|退钱|售后|能退|退掉|只退|退一件|退回商品|寄回|寄还|想退|不喜欢|不满意|不合适|不合身|买错");
    private static final Pattern CHANGE_MIND = Pattern.compile("不喜欢|不满意|不合适|不合身|买错|想退货|想退掉");
    private static final Pattern COUPON = Pattern.compile("优惠券|代金券|用券|退券|券.*(退|还|效|期)|这张券");
    private static final Pattern EXPIRES = Pattern.compile("过期|到期|失效|有效期|顺延");
    private static final Pattern COST = Pattern.compile("运费|邮费|快递费|邮资|寄回费用");
    private static final Pattern OUTBOUND = Pattern.compile("下单|结算|发来|包邮|首重|购买时|配送费");
    private static final Pattern SEND = Pattern.compile("寄回|寄还|退回商品|寄给商家|退货地址|退回去");
    private static final Pattern PART = Pattern.compile("只退|部分退|退一件|退其中|单独退|退一部分|单件退|分开退");
    private static final Pattern PRICE = Pattern.compile("价保|保价|价格保护|[补退]差价");
    private static final Pattern RECEIVED = Pattern.compile("确认收货|签收|收货后|收到货|收货已");
    private static final Pattern TIME = Pattern.compile("(?:[0-9一二两三四五六七八九十几多少]+\\s*(?:天|日|周|个月))|多久|期限|时限|截止");
    private static final Pattern DIFFERENT = Pattern.compile("价保|保价|差价|保修|发票|付款|支付|发货时间|物流|地址写错|会员|签到|推荐|预算|库存|价格|颜色|规格|商品详情|积分抵|快递到|审核|到账|退款进度|退款被拒|退货进度|配送|多久发货|什么时候发货|发货要多久");
    private static final Pattern APPLY = Pattern.compile("申请退款|怎么退[款货钱]|如何退[款货钱]|退货流程");
    private static final Pattern BARE_DURATION = Pattern.compile("^(?:那|如果|又|都|已经|过去|过|超过|满|了|有|快|才|还|现在|是)*[0-9一二两三四五六七八九十]+\\s*(?:天|日|周|个月)(?:了|呢|啊|呀|怎么办|咋办|还行吗|可以吗|[?。!])*$");
    private static final Pattern CONTINUE = Pattern.compile("^(那|如果|还|然后|这个|这样|它|多久|几天|要不要|需要|能不能|能否)|[呢吗？?]$");
    private static final Pattern PRIVATE = Pattern.compile("\\d{6,}|订单号|验证码|手机号|密码|@");
    private static final Pattern HEADING = Pattern.compile("(?m)^#{1,6}[ \\t]+[^\\n？?]+$");

    static boolean isPolicy(String text) { return has(POLICY,text); }
    private static boolean has(Pattern p,String text) { return p.matcher(text).find(); }
    private static String clean(String text) {
        return Normalizer.normalize(text,Normalizer.Form.NFKC).strip();
    }

    /** 按最近到最远读取用户话题；不分析模型回答，避免把模型自己编造的内容变成检索线索。 */
    static RagPlan plan(String question, List<String> recent) {
        String q=clean(question);
        boolean refund=has(REFUND,q), coupon=has(COUPON,q), cost=has(COST,q);
        boolean historyRefund=false, historyCoupon=false;
        for (int i=0;i<Math.min(HISTORY,recent.size());i++) {
            String prior=clean(recent.get(i));
            if (has(PRIVATE,prior) || has(DIFFERENT,prior) || has(OUTBOUND,prior)) break;
            boolean aboutCoupon=has(COUPON,prior);
            boolean aboutRefund=has(REFUND,prior) || has(RECEIVED,prior);
            if (!aboutCoupon && !aboutRefund && !has(COST,prior) && !has(TIME,prior)) break;
            historyCoupon |= aboutCoupon;
            // “退款后优惠券还会回来吗”单独出现时，不能推断买家此前讨论过收货日期。
            historyRefund |= aboutRefund && (!aboutCoupon || has(RECEIVED,prior));
        }
        boolean days = has(TIME,q);
        boolean vagueTime = days && q.length()<=32 && !refund && !coupon && !has(RECEIVED,q)
                && !has(DIFFERENT,q) && !has(OUTBOUND,q) && !cost && !has(EXPIRES,q);
        boolean follow=false;
        var topics = new LinkedHashSet<Topic>();
        if (has(PRICE,q)) topics.add(Topic.PRICE);
        if (vagueTime && !historyRefund && !historyCoupon && BARE_DURATION.matcher(q).matches()) {
            // 缺少时间起点时，不用数字硬匹配某一条商城政策。
            return new RagPlan(List.of(),false,false);
        }
        if (vagueTime && (historyRefund || historyCoupon)) {
            if (historyRefund) topics.add(Topic.DEADLINE);
            if (historyCoupon) topics.add(Topic.EXPIRY);
            follow=true;
        } else {
            if (has(PART,q)) topics.add(Topic.PARTIAL);
            if (cost) {
                if (!has(OUTBOUND,q) && (refund || historyRefund)) {
                    topics.add(Topic.RETURN_FEE);
                    follow=!refund;
                } else if (!refund || has(OUTBOUND,q)) topics.add(Topic.SHIPPING);
            }
            if (has(SEND,q) && (!cost || q.contains("寄回吗") || q.contains("寄回去吗"))) {
                topics.add(Topic.SEND_BACK);
                follow |= historyRefund;
            }
            if ((has(RECEIVED,q) && (refund || days)) || (days && refund && !coupon && !has(DIFFERENT,q))) {
                topics.add(Topic.DEADLINE);
            }
            if (historyCoupon && !coupon && has(EXPIRES,q) && !isPolicy(q) && !has(DIFFERENT,q)) {
                topics.add(Topic.EXPIRY);
                follow=true;
            } else if (coupon && (has(EXPIRES,q) || days && !refund)) topics.add(Topic.EXPIRY);
            else if (coupon && (refund || historyRefund && has(CONTINUE,q))) {
                topics.add(Topic.COUPON);
                follow |= !refund;
            }
            if (has(APPLY,q) && !has(DIFFERENT,q) && !topics.contains(Topic.PARTIAL) && !topics.contains(Topic.DEADLINE)) {
                topics.add(Topic.APPLY);
            }
            if (topics.isEmpty() && has(CHANGE_MIND,q)) {
                topics.add(Topic.APPLY);
                topics.add(Topic.DEADLINE);
                topics.add(Topic.SEND_BACK);
            }
        }
        if (topics.isEmpty()) {
            // 其他领域仍允许紧邻的一次简短追问，不把无关历史黏在新问题上。
            String prior=recent.isEmpty()?"":clean(recent.get(0));
            boolean inherit=!prior.isEmpty() && q.length()<=24 && has(CONTINUE,q) && !has(PRIVATE,prior)
                    && !has(DIFFERENT,q) && !isPolicy(q) && isPolicy(prior);
            return new RagPlan(List.of(new Focus(Topic.GENERAL,inherit?prior+"\n"+q:q)),inherit,false);
        }
        var goals=topics.stream().limit(MAX_FOCUSES).map(t -> new Focus(t,t.expansion+"\n"+q)).toList();
        return new RagPlan(goals,follow,vagueTime && goals.size()>1);
    }

    List<String> terms() { return focuses.stream().map(Focus::terms).toList(); }

    String instructions() {
        if (ambiguous) return "本轮时间起点有歧义：请先问是确认收货后，还是优惠券过期后。再分情况按本轮资料说明，明确将用户所说的时长与资料中的期限作比较。没有依据的分支只作澄清，不猜测。";
        if (focuses.size()>1) {
            // 系统提示只拼接预定义标签，不插入用户原话或文档。
            String labels=String.join("、",focuses.stream().map(f->f.topic.label).toList());
            return "请逐项核对："+labels+"。只回答有直接依据的部分，不能用一项的依据推导另一项的规则。";
        }
        return "";
    }

    private record Scored(SearchHitVO hit,double score) {}
    private static double relevance(Topic topic,SearchHitVO hit) {
        if (hit.keywordScore()<=0 && (hit.similarity()==null || hit.similarity()<0.65)) return -1;
        if (topic==Topic.GENERAL) return hit.score();
        // 同一章的 FAQ 经常共用“退款条件与申请步骤”之类的标题，不能仅靠栏目名判定命中。
        String body=HEADING.matcher(hit.content()).replaceAll("").strip();
        int end=body.indexOf('？');
        if (end<0) end=body.indexOf('?');
        String title=end<0?"":body.substring(0,end);
        int direct=0;
        for (Pattern anchor : topic.anchors) {
            if (!has(anchor,body)) return -1;
            if (has(anchor,title)) direct++;
        }
        return 0.8*hit.score()+0.2*direct/topic.anchors.size();
    }

    /** 各意图的 BM25 归一化分母不同，按意图分别重排，不让某一路的多个近似结果占满名额。 */
    List<SearchHitVO> select(List<List<SearchHitVO>> pools,int limit) {
        var selected=new LinkedHashMap<String,SearchHitVO>();
        for (int i=0;i<focuses.size() && selected.size()<limit;i++) {
            Topic topic=focuses.get(i).topic;
            var ranked=pools.get(i).stream().map(hit->new Scored(hit,relevance(topic,hit)))
                    .filter(item->item.score>=0).sorted(Comparator.comparingDouble(Scored::score).reversed()).toList();
            if (ranked.isEmpty()) continue;
            double floor=ranked.get(0).score*0.72;
            for (var item : ranked) {
                if (item.score<floor || selected.size()>=limit) break;
                SearchHitVO h=item.hit;
                selected.putIfAbsent(h.documentId()+":"+h.seq(),h);
                if (topic!=Topic.GENERAL) break;
            }
        }
        return List.copyOf(selected.values());
    }
}
