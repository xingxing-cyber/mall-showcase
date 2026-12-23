package com.yourname.mall.module.flash.task;

import com.yourname.mall.module.flash.service.FlashWorker;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FlashTask {
    private final FlashWorker worker;

    @Scheduled(fixedDelayString="${mall.flash.interval-ms:300}")
    public void handle() { worker.drain(); }
}
