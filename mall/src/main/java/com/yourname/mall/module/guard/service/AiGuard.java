package com.yourname.mall.module.guard.service;

import com.yourname.mall.common.exception.GuardException;
import com.yourname.mall.common.result.ResultCode;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.*;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;

/** 用户按 AI 轮次计数，全站按实际准备发出的模型请求计数。两者都不是金额。 */
@Service
@RequiredArgsConstructor
public class AiGuard {
    private final StringRedisTemplate redis;
    @Value("${mall.guard.daily:20}") private int daily;
    @Value("${mall.guard.outbound:600}") private int outbound;
    @Value("${mall.guard.parallel:6}") private int parallel;
    @Value("${mall.guard.personal:1}") private int personal;
    private final LongAdder busy=new LongAdder(),exhausted=new LongAdder(),errors=new LongAdder();
    private static final String PREFIX="mall:guard:{ai}:",ACTIVE=PREFIX+"active";
    private static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    private static final long LEASE_SECONDS=180;

    @org.springframework.beans.factory.annotation.Value("${mall.demo.enabled:false}")
    private boolean demo;
    @Value("${mall.demo.ai.outbound:60}") private int demoOutbound;
    @PostConstruct void validate() {
        // 临时演示身份固定为每天 20 轮；另设所有访客共享的外呼封顶，保护提供方账户。
        if (demo) { daily=20; outbound=demoOutbound; }
        if (daily<0 || outbound<0 || (demo && outbound<1) || personal<1 || parallel<1)
            throw new IllegalArgumentException("AI 日额度不能为负，并发上限必须为正数");
    }

    private record Day(long now,long end,String prefix) {
        static Day current() {
            var now=ZonedDateTime.now(ZONE);
            var date=now.toLocalDate();
            return new Day(now.toEpochSecond(),date.plusDays(1).atStartOfDay(ZONE).toEpochSecond(),PREFIX+date+":");
        }
        String turns(long user) { return prefix+"user:"+user; }
        String calls() { return prefix+"calls"; }
    }
    // 先检查后扣减；拒绝不消耗每日额度。租约不按日期分桶，跨零点仍计入并发。
    private static final DefaultRedisScript<Long> ENTER=new DefaultRedisScript<>("""
        if tonumber(redis.call('GET',KEYS[2]) or '0')>=tonumber(ARGV[4]) then return 2 end
        if tonumber(redis.call('GET',KEYS[1]) or '0')>=tonumber(ARGV[3]) then return 1 end
        for i=3,4 do redis.call('ZREMRANGEBYSCORE',KEYS[i],'-inf',ARGV[1]) end
        if redis.call('ZCARD',KEYS[3])>=tonumber(ARGV[5]) then return 3 end
        if redis.call('ZCARD',KEYS[4])>=tonumber(ARGV[6]) then return 4 end
        for i=3,4 do
            redis.call('ZADD',KEYS[i],tonumber(ARGV[1])+tonumber(ARGV[7]),ARGV[8])
            redis.call('EXPIRE',KEYS[i],ARGV[7])
        end
        redis.call('INCR',KEYS[1])
        redis.call('EXPIREAT',KEYS[1],ARGV[2])
        return 0
        """,Long.class);
    private static final DefaultRedisScript<Long> LEAVE=new DefaultRedisScript<>("""
        redis.call('ZREM',KEYS[1],ARGV[1])
        return redis.call('ZREM',KEYS[2],ARGV[1])
        """,Long.class);
    private static final DefaultRedisScript<Long> OUTBOUND=new DefaultRedisScript<>("""
        if tonumber(redis.call('GET',KEYS[1]) or '0')>=tonumber(ARGV[1]) then return 0 end
        local n=redis.call('INCR',KEYS[1])
        redis.call('EXPIREAT',KEYS[1],ARGV[2])
        return n
        """,Long.class);

    private long run(DefaultRedisScript<Long> script,List<String> keys,String... args) {
        try {
            Long result=redis.execute(script,keys,(Object[])args);
            if (result!=null) return result;
        } catch (DataAccessException ignored) { /* 不能核实额度时禁止外呼 */ }
        errors.increment();
        throw GuardException.unavailable();
    }

    public Runnable enter(long user) {
        Day day=Day.current();
        String owner=UUID.randomUUID().toString(), mine=ACTIVE+":"+user;
        long result=run(ENTER,List.of(day.turns(user),day.calls(),mine,ACTIVE),Long.toString(day.now),Long.toString(day.end),
                Integer.toString(daily),Integer.toString(outbound),Integer.toString(personal),Integer.toString(parallel),
                Long.toString(LEASE_SECONDS),owner);
        if (result==1 || result==2) throw dailyLimit(day,result==1);
        if (result!=0) {
            busy.increment();
            throw new GuardException(ResultCode.AI_BUSY,result==3 ? "您还有正在进行的对话，请等待回复后再提问" : "当前咨询人数较多，请稍后重试",2);
        }
        var released=new AtomicBoolean();
        return () -> {
            if (!released.compareAndSet(false,true)) return;
            Runnable release=() -> {
                try { redis.execute(LEAVE,List.of(mine,ACTIVE),owner); }
                catch (DataAccessException e) { errors.increment(); } // 租约到期自愈，不覆盖原始响应。
            };
            if (Schedulers.isInNonBlockingThread()) Schedulers.boundedElastic().schedule(release);
            else release.run();
        };
    }

    private GuardException dailyLimit(Day day,boolean user) {
        exhausted.increment();
        return new GuardException(ResultCode.AI_DAILY_LIMIT,(user && demo ? "此演示账号今天的 AI 对话次数（每日 20 轮）" : user ? "您今天的 AI 提问次数" : "商城今天的模型调用额度")+
                "已用完，北京时间零点重置。仍可查询我的订单。",day.end-day.now);
    }

    public void reserveCall() {
        Day day=Day.current();
        if (run(OUTBOUND,List.of(day.calls()),Integer.toString(outbound),Long.toString(day.end))==0)
            throw dailyLimit(day,false);
    }

    /** Spring AI 自动工具续轮也会经过此处。不要在 Netty 事件线程阻塞读取 Redis。 */
    public ExchangeFilterFunction modelFilter() {
        return (request,next) -> Mono.fromRunnable(this::reserveCall).subscribeOn(Schedulers.boundedElastic())
                .then(Mono.defer(() -> next.exchange(request)));
    }

    public record Quota(int limit,Long remaining,Boolean siteAvailable) {}
    public Quota quota(long user) {
        Day day=Day.current();
        try {
            var counts=redis.opsForValue().multiGet(List.of(day.turns(user),day.calls()));
            if (counts!=null) return new Quota(daily,Math.max(0,daily-number(counts.get(0))),number(counts.get(1))<outbound);
        } catch (DataAccessException | NumberFormatException ignored) { /* 不展示虚假的可用次数 */ }
        return new Quota(daily,null,null);
    }
    private long number(String value) { return value==null ? 0 : Long.parseLong(value); }
    public record Shared(long calls,long active) {}
    public record Report(int daily,int outbound,int personal,int parallel,Shared shared,long busy,long exhausted,long errors) {}
    public Report report() {
        Day day=Day.current();
        Shared shared=null;
        try {
            shared=new Shared(number(redis.opsForValue().get(day.calls())),redis.opsForZSet().count(ACTIVE,day.now+1,Double.POSITIVE_INFINITY));
        } catch (DataAccessException | NumberFormatException ignored) { /* 不用 0 伪装正常 */ }
        return new Report(daily,outbound,personal,parallel,shared,busy.sum(),exhausted.sum(),errors.sum());
    }
}
