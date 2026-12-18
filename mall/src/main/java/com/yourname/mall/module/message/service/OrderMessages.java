package com.yourname.mall.module.message.service;

import com.yourname.mall.module.message.mapper.OrderMessageMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderMessages {
    private final OrderMessageMapper mapper;

    @Transactional(propagation=Propagation.MANDATORY)
    public void send(long recipient, String orderNo, String kind, String title, String body) {
        mapper.send(recipient, orderNo, kind, title, body);
    }
}
