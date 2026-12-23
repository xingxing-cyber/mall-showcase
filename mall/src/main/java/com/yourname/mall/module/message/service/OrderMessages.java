package com.yourname.mall.module.message.service;

import com.yourname.mall.module.message.mapper.OutboxMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderMessages {
    private final OutboxMapper mapper;

    @Transactional(propagation=Propagation.MANDATORY)
    public void send(String reference,long recipient,String orderNo,String kind,String title,String body) {
        mapper.append(UUID.randomUUID().toString(),kind+":"+reference,recipient,orderNo,kind,title,body);
    }
}
