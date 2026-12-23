package com.yourname.mall.module.product.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.product.mapper.ProductSpuMapper;
import com.yourname.mall.module.product.mapper.ProductSpuMapper.Live;
import com.yourname.mall.module.product.service.SharedProductCache.Entry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.LongAdder;

@Service
@RequiredArgsConstructor
public class ProductCache {
    private final ProductSpuMapper products;
    private final SharedProductCache shared;
    private final OperationLog logs;
    private record Key(long id,long version) {}
    private static final int LOCAL_SECONDS=45, MISSING_SECONDS=3, BUDGET=16*1024*1024;
    private final Cache<Key,Entry> local=Caffeine.newBuilder()
            .maximumWeight(BUDGET).weigher((Key k,Entry e) -> e.bytes()>SharedProductCache.MAX_BYTES
                    ? BUDGET+1 : Math.max(4096,e.bytes()))
            .expireAfterWrite(Duration.ofSeconds(LOCAL_SECONDS)).recordStats().build();
    private final Cache<Long,Boolean> missing=Caffeine.newBuilder().maximumSize(4096)
            .expireAfterWrite(Duration.ofSeconds(MISSING_SECONDS)).build();
    private final LongAdder negativeHits=new LongAdder(),liveReads=new LongAdder();
    private volatile long creationEpoch;

    List<Live> live(long id) {
        long epoch=creationEpoch;
        if (missing.getIfPresent(id)!=null) {
            negativeHits.increment();
            return List.of();
        }
        liveReads.increment();
        var rows=products.live(id);
        if (rows.isEmpty()) {
            // 避免读到不存在后，新商品已在本机提交才把旧空值放回。
            synchronized (missing) {
                if (creationEpoch==epoch) missing.put(id,true);
            }
        }
        return rows;
    }

    ProductContent content(long id,List<Live> rows) {
        var key=new Key(id,rows.get(0).version());
        // get 合并本机同键并发加载；版本是键的一部分，旧请求晚到也写不到新键。
        var entry=local.get(key,k -> shared.load(id,rows));
        if (entry==null) return null;
        if (entry.value().matches(id,rows)) return entry.value();
        local.invalidate(key);
        return null;
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void onCreated(long id) {
        afterCommit(() -> {
            synchronized (missing) {
                creationEpoch++;
                missing.invalidate(id);
            }
        });
    }

    @Transactional
    public void clearLocal() {
        logs.record("商品缓存","清理本机副本","商品资料与空值缓存，不影响 Redis 及交易数据");
        afterCommit(() -> { local.invalidateAll();missing.invalidateAll(); });
    }

    private void afterCommit(Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { action.run(); }
        });
    }

    public record Report(long hits,long misses,long liveReads,long negativeHits,long entries,long negatives,
                         int localSeconds,int missingSeconds,int minSeconds,int maxSeconds,SharedProductCache.Stats shared) {}
    public Report report() {
        local.cleanUp();missing.cleanUp();
        var stats=local.stats();
        return new Report(stats.hitCount(),stats.missCount(),liveReads.sum(),negativeHits.sum(),local.estimatedSize(),
                missing.estimatedSize(),LOCAL_SECONDS,MISSING_SECONDS,SharedProductCache.MIN_SECONDS,
                SharedProductCache.MAX_SECONDS,shared.stats());
    }
}
