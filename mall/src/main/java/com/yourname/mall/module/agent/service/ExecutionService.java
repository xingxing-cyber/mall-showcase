package com.yourname.mall.module.agent.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.agent.mapper.ExecutionMapper;
import com.yourname.mall.module.agent.vo.AgentTrace;
import com.yourname.mall.module.agent.vo.ExecutionEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ExecutionService {
    private final ExecutionMapper mapper;
    private final ObjectMapper json;
    private static final Set<String> RESULTS=Set.of("DONE","STOPPED","CART_REVIEW");
    private static final Set<String> PLANS=Set.of("PENDING","ADDED","EXPIRED","DECLINED","CHANGED","REPLACED","REVOKED","STOCK_CHANGED");

    public record Decision(long id,String state,LocalDateTime decided,long expiresAt) {}
    public record Run(long id,LocalDateTime created,long agentId,String name,int version,String reason,
                      long elapsedMs,int rounds,int tools,Integer totalTokens,BigDecimal cost,
                      Decision plan,boolean legacy,List<ExecutionEvent> events) {}

    public PageResult<Run> list(int pageNo,Long id,Long agent,Integer days,Integer version,String result,String plan) {
        if (pageNo<1 || (version!=null && (version<=0 || agent==null)) || (id!=null && id<=0) || (agent!=null && agent<=0) || (days!=null && (days<1 || days>365))
                || (result!=null && !RESULTS.contains(result)) || (plan!=null && !PLANS.contains(plan)))
            throw BusinessException.of(ResultCode.PARAM_ERROR,"请检查任务筛选条件");
        var page=mapper.list(PageResult.request(pageNo),id,agent,days,version,result,plan,System.currentTimeMillis());
        return new PageResult<>(page.getRecords().stream().map(row -> view(row,false)).toList(),page.getTotal());
    }

    public Run detail(long id) {
        var row=mapper.find(id,System.currentTimeMillis());
        if (row==null) throw BusinessException.of(ResultCode.NOT_FOUND,"执行记录不存在");
        return view(row,true);
    }

    Run view(ExecutionMapper.Row row,boolean detail) {
        try {
            var trace=json.readValue(row.summary(),AgentTrace.class);
            boolean legacy=row.events()==null;
            List<ExecutionEvent> events=legacy ? trace.steps().stream().map(s -> new ExecutionEvent("TOOL",0,s.label(),
                    s.success()?"SUCCESS":"FAILED",s.elapsedMs(),null,null,null,null,null)).toList()
                    : json.readValue(row.events(),new TypeReference<>() {});
            var calls=events.stream().filter(e -> "MODEL".equals(e.kind())).toList();
            // 不把某一轮未上报的用量当成 0，也不用当前单价倒推历史费用。
            Integer tokens=null;
            BigDecimal cost=null;
            if (legacy && row.tokenCount()>0) tokens=row.tokenCount();
            if (!legacy && calls.size()==trace.rounds()) {
                if (calls.stream().allMatch(c -> c.totalTokens()!=null))
                    tokens=calls.stream().mapToInt(ExecutionEvent::totalTokens).sum();
                if (calls.stream().allMatch(c -> c.cost()!=null))
                    cost=calls.stream().map(ExecutionEvent::cost).reduce(BigDecimal.ZERO,BigDecimal::add);
            }
            var plan=row.planId()==null ? null : new Decision(row.planId(),row.planState(),row.decided(),row.expiresAt());
            return new Run(row.id(),row.created(),trace.id(),trace.name(),trace.version(),trace.reason(),trace.elapsedMs(),
                    trace.rounds(),trace.steps().size(),tokens,cost,plan,legacy,detail?events:null);
        } catch (JsonProcessingException e) { throw new IllegalStateException("执行摘要解析失败"); }
    }
}
