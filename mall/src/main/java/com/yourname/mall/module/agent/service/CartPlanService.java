package com.yourname.mall.module.agent.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.agent.mapper.CartPlanMapper;
import com.yourname.mall.module.agent.mapper.CartPlanMapper.Row;
import com.yourname.mall.module.agent.vo.AgentTrace;
import com.yourname.mall.module.cart.service.CartService;
import com.yourname.mall.module.order.vo.SelectionItem;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 试算回复 ID 同时是持久化幂等键。只接受登录身份和用户决策，不接受客户端提交的商品行。 */
@Service
@RequiredArgsConstructor
public class CartPlanService {
    private final CartPlanMapper plans;
    private final CartService cart;
    private final ObjectMapper json;
    @Value("${mall.agent.cart-plan-seconds:300}") private int lifetime;

    public record Line(long skuId,long spuId,String name,String skuName,int quantity,BigDecimal unitPrice) {}
    public record Plan(long id,String state,long expiresAt,List<Line> items) {}

    private static String state(Row row) {
        return "PENDING".equals(row.state()) && System.currentTimeMillis()>=row.expiresAt() ? "EXPIRED" : row.state();
    }

    private List<SelectionItem> decode(Row row) {
        try { return json.readValue(row.snapshot(),new TypeReference<>() {}); }
        catch (JsonProcessingException e) { throw new IllegalStateException("加购快照不可读"); }
    }

    private Plan view(Row row) {
        if (row==null) throw BusinessException.of(ResultCode.NOT_FOUND,"加购清单不存在");
        var lines=decode(row).stream().map(i -> new Line(i.skuId(),i.spuId(),i.name(),i.skuName(),i.quantity(),i.unitPrice())).toList();
        return new Plan(row.id(),state(row),row.expiresAt(),lines);
    }

    public Plan get(long user,long id) { return view(plans.find(id,user)); }

    @Transactional(propagation=Propagation.MANDATORY)
    public Plan offer(long user,long session,long message,AgentTrace trace,List<SelectionItem> items) {
        if (plans.exposed(trace.id(),trace.version())==null) return null;
        plans.replace(session);
        long expires=System.currentTimeMillis()+1000L*Math.max(1,Math.min(lifetime,1800));
        try {
            plans.create(message,user,session,trace.id(),trace.version(),json.writeValueAsString(items),expires);
        } catch (JsonProcessingException e) { throw new IllegalStateException("加购快照保存失败"); }
        return get(user,message);
    }

    // 只允许紧接试算/清单的同会话、同导购版本追问。移动展示位置，不复制任务或延长有效期。
    @Transactional(propagation=Propagation.MANDATORY)
    public Plan review(long user,long session,long last,AgentService.Guide guide) {
        var row=plans.previous(last,user,session,guide.id(),guide.version());
        return row==null ? null : view(row);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void move(long id,long message) { plans.move(id,message); }

    public void attach(long user,long session,Map<Long,Map<String,Object>> replies) {
        for (var row : plans.history(session,user)) {
            if (row.displayId()!=row.id() && replies.containsKey(row.id())) replies.get(row.id()).put("planMoved",true);
            var reply=replies.get(row.displayId());
            if (reply!=null) reply.put("cartPlan",view(row));
        }
    }

    @Transactional
    public Plan decide(long user,long id,boolean confirm) {
        var row=plans.lock(id,user);
        if (row==null || !"PENDING".equals(row.state())) return view(row);
        String result=state(row);
        if ("PENDING".equals(result)) {
            result=confirm ? cart.addSelection(user,decode(row),row.expiresAt()).name() : "DECLINED";
        }
        // 与购物车写入同一事务；失败时一起回滚。并发点击读到的是第一次提交后的终态。
        if (plans.finish(id,result)!=1) throw new IllegalStateException("加购状态冲突");
        return get(user,id);
    }
}
