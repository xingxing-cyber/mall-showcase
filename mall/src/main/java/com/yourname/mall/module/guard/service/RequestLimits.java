package com.yourname.mall.module.guard.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.yourname.mall.common.exception.GuardException;
import com.yourname.mall.common.result.ResultCode;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

@Service
@RequiredArgsConstructor
public class RequestLimits {
    public enum Rule {
        LOGIN("登录",15), REGISTER("注册",5), READ("浏览与查询",300), WRITE("其他写操作",90),
        ORDER("创建订单",10), FLASH("秒杀抢购",20), CALLBACK("支付回调",300), PROBE("模型连接测试",6), CHAT("客服提问",10);
        final String label;
        final int fallback;
        Rule(String label,int fallback) { this.label=label; this.fallback=fallback; }
    }
    private final StringRedisTemplate redis;
    private final Environment env;
    @Value("${mall.ai.requests-per-minute:10}") private int chatLimit;
    private final Map<Rule,Integer> caps=new EnumMap<>(Rule.class);
    private final Map<Rule,LongAdder> denials=new EnumMap<>(Rule.class);
    private final LongAdder localChecks=new LongAdder();
    private volatile long retryAt;
    private record Window(long start,AtomicInteger count) {}
    private final Cache<String,Window> local=Caffeine.newBuilder().maximumSize(16384)
            .expireAfterWrite(Duration.ofMinutes(1)).build();
    private static final DefaultRedisScript<Long> CHECK=new DefaultRedisScript<>("""
        local n=redis.call('INCR',KEYS[1])
        if n==1 then redis.call('EXPIRE',KEYS[1],60) end
        if n>tonumber(ARGV[1]) then return math.max(1,redis.call('TTL',KEYS[1])) end
        return 0
        """,Long.class);

    @PostConstruct void configure() {
        for (var rule:Rule.values()) {
            int cap=rule==Rule.CHAT ? chatLimit : env.getProperty("mall.guard."+rule.name().toLowerCase(Locale.ROOT),Integer.class,rule.fallback);
            if (cap<1) throw new IllegalArgumentException("每分钟限制必须为正数："+rule);
            caps.put(rule,cap);
            denials.put(rule,new LongAdder());
        }
    }

    public void check(Rule rule,String subject) {
        String key="mall:guard:minute:"+rule+":"+subject;
        int cap=caps.get(rule);
        Long wait=null;
        if (System.currentTimeMillis()>=retryAt) {
            try { wait=redis.execute(CHECK,List.of(key),Integer.toString(cap)); }
            catch (DataAccessException e) { retryAt=System.currentTimeMillis()+5000; }
        }
        // Redis 故障仍能浏览、查单。付费能力另有独立的强制准入，不能靠这里的本机计数放行。
        if (wait==null) {
            localChecks.increment();
            var window=local.get(key,k -> new Window(System.nanoTime(),new AtomicInteger()));
            if (window.count().incrementAndGet()<=cap) return;
            wait=Math.max(1,60-Duration.ofNanos(System.nanoTime()-window.start()).toSeconds());
        }
        if (wait>0) {
            denials.get(rule).increment();
            throw new GuardException(rule==Rule.CHAT ? ResultCode.AI_RATE_LIMIT : ResultCode.RATE_LIMIT,
                    rule.label+"太频繁，请在 "+wait+" 秒后重试",wait);
        }
    }

    public record Row(String rule,String label,int limit,long blocked) {}
    public record Report(List<Row> rules,long localChecks,boolean fallback) {}
    public Report report() {
        return new Report(caps.entrySet().stream().map(e -> new Row(e.getKey().name(),e.getKey().label,
                e.getValue(),denials.get(e.getKey()).sum())).toList(),localChecks.sum(),System.currentTimeMillis()<retryAt);
    }
}
