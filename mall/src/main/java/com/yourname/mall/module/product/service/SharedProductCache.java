package com.yourname.mall.module.product.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yourname.mall.module.product.mapper.ProductSpuMapper.Live;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.LongAdder;

/** Redis 仅用于公开资料加速。故障时短暂绕开该层，不影响真实的数据库异常向上传递。 */
@Service
@Slf4j
@RequiredArgsConstructor
class SharedProductCache {
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final ProductContentReader reader;
    static final int MIN_SECONDS=300, MAX_SECONDS=420, MAX_BYTES=256*1024;
    private static final DefaultRedisScript<Long> UNLOCK=new DefaultRedisScript<>("""
        if redis.call('get',KEYS[1])==ARGV[1] then return redis.call('del',KEYS[1]) end
        return 0
        """,Long.class);
    private final LongAdder hits=new LongAdder(),loads=new LongAdder(),errors=new LongAdder(),
            invalid=new LongAdder(),waits=new LongAdder(),bypasses=new LongAdder();
    private volatile long retryAt;

    record Entry(ProductContent value,int bytes) {}
    record Stats(long hits,long loads,long errors,long invalid,long waits,long bypasses,boolean coolingDown) {}
    Stats stats() {
        return new Stats(hits.sum(),loads.sum(),errors.sum(),invalid.sum(),waits.sum(),bypasses.sum(),coolingDown());
    }

    Entry load(long id,List<Live> live) {
        long version=live.get(0).version();
        String key="mall:product:content:v1:"+id+":"+version;
        String lock=key+":lock",token=UUID.randomUUID().toString();
        boolean owner=false;
        try {
            if (!coolingDown()) {
                try {
                    var entry=read(key,id,live);
                    if (entry!=null) return entry;
                    owner=Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(lock,token,Duration.ofSeconds(4)));
                    // 获锁后再查一次。别的实例持锁时限次等待，超出预算只查库、不覆盖持锁人的数据。
                    if (owner) {
                        entry=read(key,id,live);
                    } else {
                        waits.increment();
                        for (int i=0;i<5 && entry==null && pause();i++) entry=read(key,id,live);
                    }
                    if (entry!=null) return entry;
                } catch (DataAccessException e) { unavailable(); }
            }
            if (!owner || coolingDown()) bypasses.increment();
            loads.increment();
            var value=reader.read(id,version);
            if (value==null || !value.matches(id,live)) return null;
            try {
                String payload=json.writeValueAsString(value);
                int bytes=payload.getBytes(StandardCharsets.UTF_8).length;
                if (owner && !coolingDown() && bytes<=MAX_BYTES) {
                    int seconds=ThreadLocalRandom.current().nextInt(MIN_SECONDS,MAX_SECONDS+1);
                    try { redis.opsForValue().set(key,payload,Duration.ofSeconds(seconds)); }
                    catch (DataAccessException e) { unavailable(); }
                }
                return new Entry(value,bytes);
            } catch (JsonProcessingException e) {
                invalid.increment();
                return new Entry(value,MAX_BYTES+1);
            }
        } finally {
            if (owner) {
                try { redis.execute(UNLOCK,List.of(lock),token); }
                catch (DataAccessException e) { unavailable(); }
            }
        }
    }

    private Entry read(String key,long id,List<Live> live) {
        String raw=redis.opsForValue().get(key);
        if (raw==null) return null;
        int bytes=raw.getBytes(StandardCharsets.UTF_8).length;
        if (bytes<=MAX_BYTES) {
            try {
                var value=json.readValue(raw,ProductContent.class);
                if (value!=null && value.matches(id,live)) {
                    hits.increment();
                    return new Entry(value,bytes);
                }
            } catch (JsonProcessingException ignored) { /* 非法内容按未命中处理，由持锁人覆盖 */ }
        }
        invalid.increment();
        return null;
    }

    private boolean pause() {
        try { Thread.sleep(20); return true; }
        catch (InterruptedException e) { Thread.currentThread().interrupt();return false; }
    }
    private boolean coolingDown() { return System.currentTimeMillis()<retryAt; }
    private void unavailable() {
        errors.increment();
        if (!coolingDown()) log.warn("商品资料缓存暂不可用，5 秒内直接回源");
        retryAt=System.currentTimeMillis()+5000;
    }
}
