package com.yourname.mall.module.message.service;

import com.yourname.mall.module.message.mapper.OutboxMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeliveryDispatcher {
    private final OutboxMapper mapper;
    private final DeliveryService delivery;
    private final RabbitPublisher publisher;
    @Value("${mall.delivery.rabbit:false}") private boolean rabbit;

    // 领取和回写是独立条件更新，等待 broker 确认时不持有数据库事务。
    public void dispatch() {
        for (var row:mapper.due()) {
            String id=row.eventId();
            if (row.attempts()>=6) { mapper.exhausted(id); continue; }
            String lease=UUID.randomUUID().toString();
            if (mapper.claim(id,row.attempts(),lease)!=1) continue;
            String failure;
            try {
                if (!rabbit) { delivery.consume(id); continue; }
                failure=publisher.publish(id);
                if (failure==null) { mapper.confirmed(id,lease); continue; }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return; // 停机中断，租约过期后再领取。
            } catch (Exception e) {
                failure=rabbit?"PUBLISH_ERROR":"DELIVERY_ERROR";
                log.warn("通知投递异常: {}",e.getClass().getSimpleName());
            }
            mapper.failed(id,lease,failure,5 << row.attempts());
            if (rabbit) break; // 队列不可达时暂缓后续领取，避免整批耗尽重试次数。
        }
    }
}
