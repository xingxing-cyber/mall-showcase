package com.yourname.mall.module.ai.service;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.module.ai.mapper.AiUsageMapper;
import com.yourname.mall.module.ai.service.ModelSettings.Profile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@Slf4j
@RequiredArgsConstructor
public class AiUsage {
    private final AiUsageMapper mapper;
    public enum Scene { PRIMARY, BACKUP, AGENT, TEST, INDEX, SEARCH }
    public enum Outcome { SUCCESS, FAILED, TIMEOUT, CANCELLED }

    public record Sample(long elapsedMs,Integer input,Integer output,Integer total,BigDecimal cost) {}

    // 每次模型尝试只记一条。流式响应可能重复报告累计用量，不把每个片段相加。
    public static class Meter {
        private final long start = System.nanoTime();
        private final AtomicBoolean finished = new AtomicBoolean();
        private int input,output,total;
        public void track(Usage usage) {
            if (usage==null) return;
            accept(usage.getPromptTokens(),usage.getCompletionTokens(),usage.getTotalTokens());
        }
        public void accept(Integer in,Integer out,Integer all) {
            if (in!=null) input=Math.max(input,in);
            if (out!=null) output=Math.max(output,out);
            total=Math.max(total,Math.max(input+output,all==null?0:all));
        }
        public int tokens() { return total; }
        public Sample sample(Profile p) {
            boolean split=total>0 && total==input+output;
            return new Sample(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start),split?input:null,
                    split?output:null,total==0?null:total,cost(p));
        }
        private BigDecimal cost(Profile p) {
            if (total==0 || input+output!=total || p.inputRate()==null || p.outputRate()==null) return null;
            return p.inputRate().multiply(BigDecimal.valueOf(input))
                    .add(p.outputRate().multiply(BigDecimal.valueOf(output))).movePointLeft(6);
        }
    }
    public Sample record(Profile p,Scene scene,Meter meter,Outcome outcome) {
        var sample=meter.sample(p);
        if (!meter.finished.compareAndSet(false,true)) return sample;
        try {
            mapper.record(
                p.id(), p.label(), p.model(), scene.name(),
                outcome.name(), sample.elapsedMs(),sample.input(),sample.output(),sample.total(),sample.cost());
        } catch (RuntimeException e) {
            log.warn("AI 调用统计写入失败: {}",e.getClass().getSimpleName());
        }
        return sample;
    }

    @Transactional(readOnly=true)
    public Map<String,Object> overview(boolean tests, boolean knowledge) {
        return Map.of("today",mapper.today(tests,knowledge),"trend",mapper.trend(tests,knowledge),"models",mapper.models(tests,knowledge),
                "feedback",tests || knowledge ? List.of() : mapper.feedback());
    }

    public PageResult<Map<String,Object>> records(boolean tests, boolean knowledge, Outcome outcome, int pageNo) {
        return PageResult.of(mapper.records(PageResult.request(pageNo),tests,knowledge,outcome==null ? null : outcome.name()));
    }
}

