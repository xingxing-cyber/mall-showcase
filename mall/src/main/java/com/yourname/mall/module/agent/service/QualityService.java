package com.yourname.mall.module.agent.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.agent.mapper.QualityMapper;
import com.yourname.mall.module.agent.vo.ExecutionEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Service
@RequiredArgsConstructor
public class QualityService {
    private final QualityMapper mapper;
    private final AgentService agents;
    private final ExecutionService executions;
    private static final int LIMIT=1000;

    public record Report(LocalDateTime until,int limit,Summary current,Summary baseline) {}
    public record Summary(int version,String name,int maxSteps,int maxTokens,int timeoutSeconds,
                          int tasks,boolean truncated,int completed,Long p95Ms,Map<String,Integer> reasons,
                          int modelCalls,int modelOk,int toolCalls,int toolOk,int legacy,
                          Long tokens,int tokenSamples,BigDecimal cost,BigDecimal avgCost,int costSamples,
                          int votes,int helpful,Map<String,Integer> decisions,List<GuideBenchmark.Check> checks) {}

    public List<QualityMapper.Guide> guides() { return mapper.guides(); }

    @Transactional(readOnly=true)
    public Report compare(long agent,int version,Integer baseline,int days) {
        if (agent<=0 || version<=0 || (baseline!=null && (baseline<=0 || baseline==version)) || !Set.of(1,7,30,90).contains(days))
            throw BusinessException.of(ResultCode.PARAM_ERROR,"请检查版本和统计时间范围");
        var now=LocalDateTime.now();
        return new Report(now,LIMIT,summary(agent,version,days,now),baseline==null?null:summary(agent,baseline,days,now));
    }

    private Summary summary(long agent,int version,int days,LocalDateTime now) {
        var config=agents.snapshot(agent,version);
        var rows=mapper.sample(agent,version,now.minusDays(days),now,now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),LIMIT+1);
        var reasons=new TreeMap<String,Integer>();
        var decisions=new TreeMap<String,Integer>();
        int modelCalls=0,modelOk=0,toolCalls=0,toolOk=0,legacy=0,tokenSamples=0,costSamples=0,votes=0,helpful=0;
        long tokens=0;
        BigDecimal cost=BigDecimal.ZERO;
        int count=Math.min(LIMIT,rows.size());
        long[] elapsed=new long[count];
        for (int i=0;i<count;i++) {
            var row=rows.get(i);
            var run=executions.view(row,true);
            elapsed[i]=run.elapsedMs();
            reasons.merge(run.reason(),1,Integer::sum);
            if (run.plan()!=null) decisions.merge(run.plan().state(),1,Integer::sum);
            if (row.rating()!=null) votes++;
            if ("有帮助".equals(row.rating())) helpful++;
            if (run.legacy()) legacy++;
            for (ExecutionEvent e:run.events()) {
                boolean ok="SUCCESS".equals(e.outcome());
                if ("MODEL".equals(e.kind())) { modelCalls++; if (ok) modelOk++; }
                if ("TOOL".equals(e.kind())) { toolCalls++; if (ok) toolOk++; }
            }
            // 旧摘要无法证明每轮用量完整。没有模型调用的任务也不能拉低单次费用。
            if (run.legacy() || run.rounds()==0) continue;
            if (run.totalTokens()!=null) { tokens+=run.totalTokens(); tokenSamples++; }
            if (run.cost()!=null) { cost=cost.add(run.cost()); costSamples++; }
        }
        Arrays.sort(elapsed);
        Long p95=count==0?null:elapsed[(count*95+99)/100-1];
        return new Summary(version,config.name(),config.maxSteps(),config.maxTokens(),config.timeoutSeconds(),
                count,rows.size()>LIMIT,reasons.getOrDefault("DONE",0),p95,reasons,modelCalls,modelOk,toolCalls,toolOk,legacy,
                tokenSamples==0?null:tokens,tokenSamples,costSamples==0?null:cost,
                costSamples==0?null:cost.divide(BigDecimal.valueOf(costSamples),12,RoundingMode.HALF_UP),costSamples,
                votes,helpful,decisions,GuideBenchmark.run(config));
    }
}
