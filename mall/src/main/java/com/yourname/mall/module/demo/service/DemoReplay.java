package com.yourname.mall.module.demo.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.agent.dto.ToolCall;
import com.yourname.mall.module.agent.service.CatalogTools.Match;
import com.yourname.mall.module.agent.service.PricingTools.Coupons;
import com.yourname.mall.module.agent.service.PricingTools.Estimate;
import com.yourname.mall.module.agent.service.ToolRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 仅替换模型规划：按固定任务调用真实工具，不接受客户端提供的工具名、用户 ID 或券 ID。 */
@Service
@RequiredArgsConstructor
public class DemoReplay {
    private static final List<String> ALLOWED=List.of("searchProducts","calculateOrderPrice","getAvailableCoupons");
    private final ToolRegistry tools;
    private final ObjectMapper json;
    public record Step(String tool, String label, long elapsedMs) {}
    public record Replay(List<Step> steps, Estimate before, Estimate after) {}

    @Transactional(readOnly=true)
    public Replay run(long uid, int budget) {
        if (budget<1 || budget>999999) throw BusinessException.of(ResultCode.PARAM_ERROR,"预算需在 1 到 999999 元之间");
        List<Step> steps=new ArrayList<>();
        var items=new ArrayList<Map<String,Object>>();
        for (String term: List.of("轻薄笔记本电脑","无线降噪耳机")) {
            var matches=(List<?>) call(uid,steps,"searchProducts","搜索"+term+"，选择最低价在售规格",Map.of("keyword",term));
            var sku=matches.stream().map(Match.class::cast).flatMap(m -> java.util.stream.StreamSupport.stream(m.variants().spliterator(),false))
                    .min(Comparator.comparing((JsonNode v) -> v.path("price").decimalValue())
                            .thenComparingLong(v -> v.path("skuId").asLong()))
                    .orElseThrow(() -> BusinessException.of(ResultCode.NOT_FOUND,"暂无可用的"+term+"规格"));
            items.add(Map.of("skuId",sku.path("skuId").asLong(),"quantity",1));
        }
        var before=(Estimate) call(uid,steps,"calculateOrderPrice","试算含运费总价",Map.of("items",items,"budget",budget));
        var available=(Coupons) call(uid,steps,"getAvailableCoupons","查询当前访客的适用券",Map.of("items",items));
        var after=before;
        if (!available.coupons().isEmpty()) {
            var best=available.coupons().get(0);
            after=(Estimate) call(uid,steps,"calculateOrderPrice","选用「"+best.title()+"」重新试算",
                    Map.of("items",items,"budget",budget,"couponId",best.id()));
        }
        return new Replay(steps,before,after);
    }

    private Object call(long uid,List<Step> steps,String name,String label,Map<String,?> args) {
        var result=tools.run(uid,ALLOWED,new ToolCall(name,json.valueToTree(args)));
        if (!result.success()) throw BusinessException.of(result.code(),result.message());
        steps.add(new Step(name,label,result.elapsedMs()));
        return result.output();
    }
}
