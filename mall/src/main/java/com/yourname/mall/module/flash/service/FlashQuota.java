package com.yourname.mall.module.flash.service;

import com.yourname.mall.module.flash.mapper.FlashMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class FlashQuota {
    private final FlashMapper mapper;
    private final FlashGate gate;

    @Transactional(propagation=Propagation.MANDATORY)
    public void releaseOrder(String no) {
        Long sale=mapper.saleForOrder(no);
        if (sale!=null && mapper.close(no)==1) release(sale);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void release(long sale) {
        if (mapper.release(sale)!=1) throw new IllegalStateException("活动占用数不一致");
        var balance=mapper.balance(sale);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { gate.sync(sale,0,"",balance); }
        });
    }
}
