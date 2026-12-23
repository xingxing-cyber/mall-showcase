package com.yourname.mall.module.message.task;

import com.yourname.mall.module.message.service.DeliveryDispatcher;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DeliveryTask {
    private final DeliveryDispatcher dispatcher;

    @Scheduled(fixedDelayString="${mall.delivery.interval-ms:1000}")
    public void sendPending() { dispatcher.dispatch(); }
}
