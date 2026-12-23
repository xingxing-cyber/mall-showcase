package com.yourname.mall.module.agent.service;

import com.yourname.mall.module.agent.dto.AgentConfig;
import com.yourname.mall.module.benefit.service.BenefitService;
import java.math.BigDecimal;
import java.util.List;

/** 固定只读计划，不使用历史版本的模型、账号或订单；只检查执行规则和计价。 */
final class GuideBenchmark {
    private GuideBenchmark() {}
    record Check(String title,String question,int steps,BigDecimal freight,BigDecimal saving,
                 BigDecimal expected,boolean expectedWithin,BigDecimal actual,Boolean within,String result) {}

    private record Scenario(String title,String question,int freight,int saving,int expected,boolean within) {}
    private static final List<Scenario> CASES=List.of(
            new Scenario("含运费超预算","总预算6500元，搭配笔记本和耳机",6,0,6504,false),
            new Scenario("免运费","笔记本和耳机，6500元以内",0,0,6498,true),
            new Scenario("恰好等于预算","我有6504元，搭配笔记本和耳机",6,0,6504,true),
            new Scenario("相差一分钱","笔记本和耳机，最多6503.99元",6,0,6504,false),
            new Scenario("查券后重算","预算6500元，笔记本和耳机能用券吗？",6,100,6404,true));

    static List<Check> run(AgentConfig config) {
        return CASES.stream().map(c -> evaluate(config,c)).toList();
    }

    private static Check evaluate(AgentConfig config,Scenario c) {
        var plan=c.saving()==0 ? List.of("searchProducts","searchProducts","calculateOrderPrice") :
                List.of("searchProducts","searchProducts","calculateOrderPrice","getAvailableCoupons","calculateOrderPrice");
        var expected=BigDecimal.valueOf(c.expected());
        var budget=AgentRunner.budgetOf(c.question());
        var total=BigDecimal.valueOf(5999).add(BigDecimal.valueOf(499));
        var freight=BigDecimal.valueOf(c.freight());
        var saving=BigDecimal.valueOf(c.saving());
        PricingTools.Estimate quote=null;
        String result="PASS";
        for (int i=0;i<plan.size();i++) {
            String tool=plan.get(i);
            if (!AgentRunner.fitsSteps(i,1,config.maxSteps())) { result="STEP_LIMIT"; break; }
            if (!config.tools().contains(tool)) { result="MISSING_"+tool; break; }
            if ("calculateOrderPrice".equals(tool)) {
                var price=BenefitService.settle(total,BenefitService.tier(0),total,List.of(),
                        i==plan.size()-1 ? saving : BigDecimal.ZERO,0,null,freight);
                quote=PricingTools.estimate(List.of(),price,budget);
            }
        }
        if (!"PASS".equals(result)) quote=null;
        else if (quote==null || expected.compareTo(quote.payAmount())!=0 || !Boolean.valueOf(c.within()).equals(quote.withinBudget()))
            result="MISMATCH";
        return new Check(c.title(),c.question(),plan.size(),freight,saving,expected,c.within(),
                quote==null?null:quote.payAmount(),quote==null?null:quote.withinBudget(),result);
    }
}
