package com.yourname.mall.module.message.task;

import com.yourname.mall.module.message.service.DeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Configuration(proxyBeanMethods=false)
@ConditionalOnProperty(name="mall.delivery.rabbit",havingValue="true")
@RequiredArgsConstructor
public class RabbitInbox {
    private final DeliveryService delivery;

    @Bean
    static Queue notificationQueue(@Value("${mall.delivery.queue:mall.notification.v1}") String name) {
        return new Queue(name,true,false,false);
    }

    // AUTO 在事务服务成功返回后确认。消费异常由本地任务表重新驱动，不在 broker 上热循环。
    @RabbitListener(queues="${mall.delivery.queue:mall.notification.v1}")
    public void receive(Message message) {
        if (message.getBody().length!=36) return;
        String event=new String(message.getBody(),StandardCharsets.US_ASCII);
        try { if (!UUID.fromString(event).toString().equals(event)) return; }
        catch (IllegalArgumentException invalid) { return; }
        delivery.consume(event);
    }
}
