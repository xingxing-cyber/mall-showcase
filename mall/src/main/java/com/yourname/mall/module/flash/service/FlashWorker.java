package com.yourname.mall.module.flash.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.flash.mapper.FlashMapper;
import com.yourname.mall.module.flash.mapper.FlashMapper.Job;
import com.yourname.mall.module.message.service.OrderMessages;
import com.yourname.mall.module.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Slf4j
@Service
@RequiredArgsConstructor
public class FlashWorker {
    private final FlashMapper mapper;
    private final OrderService orders;
    private final OrderMessages messages;
    private final FlashQuota quota;
    private final TransactionTemplate tx;

    public void drain() {
        for (Job job : mapper.due()) {
            try {
                tx.executeWithoutResult(status -> place(job));
            } catch (RuntimeException ex) {
                // 必须先完整回滚订单事务，再在独立事务中记录失败或延迟重试。
                boolean business=ex instanceof BusinessException;
                if (!business) log.warn("秒杀任务 #{} 第 {} 次失败：{}",job.id(),job.attempts()+1,ex.getClass().getSimpleName());
                tx.executeWithoutResult(status -> {
                    if (!business && job.attempts()<3) {
                        mapper.defer(job,1<<job.attempts());
                        return;
                    }
                    String reason=business ? "库存不足、商品或账号状态已变化" : "系统繁忙，未生成订单";
                    if (mapper.fail(job,reason)==1) quota.release(job.saleId());
                });
            }
        }
    }

    private void place(Job job) {
        if (mapper.lock(job)==null) return;
        var command=mapper.command(job.id());
        if (command.enabled()!=1) throw BusinessException.of(ResultCode.USER_DISABLED,"账号不可用");
        var order=orders.createFlash(job.userId(),command.receiverInfo(),job.saleId(),command.skuId(),
                command.listPrice(),command.price());
        String no=order.getOrderNo();
        if (mapper.complete(job.id(),no)!=1) throw new IllegalStateException("秒杀请求已变化");
        messages.send(no,job.userId(),no,"flash","秒杀订单已生成","请在订单倒计时结束前完成支付，当前状态以订单详情为准。");
    }
}
