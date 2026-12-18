package com.yourname.mall.module.order.task;

import com.yourname.mall.module.order.service.OrderTimeoutService;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderTimeoutTask {
    private final OrderTimeoutService timeouts;

    // 上一轮完成后再计时，避免扫描任务堆积。
    @Scheduled(fixedDelayString = "${mall.order.scan-interval-ms:60000}")
    public void scanAndCancel() {
        timeouts.scanAndCancel();
    }
}
