package com.yourname.mall.module.message.service;

import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
@RequiredArgsConstructor
public class RabbitPublisher {
    private final RabbitTemplate template;
    @Value("${mall.delivery.queue:mall.notification.v1}") private String queue;

    public String publish(String event) throws Exception {
        var correlation=new CorrelationData();
        var message=MessageBuilder.withBody(event.getBytes(StandardCharsets.US_ASCII))
                .setContentType("text/plain").setDeliveryMode(MessageDeliveryMode.PERSISTENT).setMessageId(event).build();
        template.send("",queue,message,correlation);
        try {
            var confirm=correlation.getFuture().get(4,TimeUnit.SECONDS);
            if (correlation.getReturned()!=null) return "UNROUTABLE";
            return confirm.isAck()?null:"NACK";
        } catch (TimeoutException timeout) { return "CONFIRM_TIMEOUT"; }
    }
}
