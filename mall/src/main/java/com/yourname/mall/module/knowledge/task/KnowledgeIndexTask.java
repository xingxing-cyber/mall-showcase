package com.yourname.mall.module.knowledge.task;

import com.yourname.mall.module.knowledge.service.KnowledgeIndexWorker;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** 数据库即持久队列。单独的工作线程不占用订单调度器，也不在请求模型时持有事务。 */
@Component
@RequiredArgsConstructor
@Slf4j
public class KnowledgeIndexTask {
    private final KnowledgeIndexWorker service;
    private final java.util.concurrent.ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r,"knowledge-indexer");
        thread.setDaemon(true);
        return thread;
    });

    @PostConstruct
    void start() {
        worker.scheduleWithFixedDelay(this::poll,1,1,TimeUnit.SECONDS);
    }

    @PreDestroy
    void stop() {
        worker.shutdownNow();
    }

    private void poll() {
        try {
            service.processNext();
        } catch (Exception e) {
            log.warn("向量索引队列暂不可用：{}",e.getClass().getSimpleName());
        }
    }
}

