package com.yourname.mall.module.message.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.message.mapper.OrderMessageMapper;
import com.yourname.mall.module.message.mapper.OutboxMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DeliveryService {
    private final OutboxMapper mapper;
    private final OrderMessageMapper messages;
    private final OperationLog logs;
    @Value("${mall.delivery.rabbit:false}") private boolean rabbit;
    private static final Set<String> STATES=Set.of("READY","SENDING","SENT","RETRY","DEAD","DONE");
    public record Report(boolean rabbit,List<OutboxMapper.Count> counts,PageResult<OutboxMapper.Entry> page) {}

    @Transactional
    public void consume(String event) {
        String state=mapper.lock(event);
        if (state==null || "DONE".equals(state)) return;
        if (messages.deliver(event)!=1 || mapper.finish(event)!=1) throw new IllegalStateException("通知写入失败");
    }

    @Transactional(readOnly=true)
    public Report list(String state,int pageNo) {
        if (pageNo<1 || (state!=null && !STATES.contains(state)))
            throw BusinessException.of(ResultCode.PARAM_ERROR,"请检查通知筛选条件");
        return new Report(rabbit,mapper.counts(),PageResult.of(mapper.list(PageResult.request(pageNo),state)));
    }

    @Transactional
    public void replay(long id,int replays) {
        if (mapper.replay(id,replays)!=1) throw BusinessException.of(ResultCode.PARAM_ERROR,"仅可重试当前已暂停的通知，请刷新");
        logs.record("站内通知","重新投递","任务 #"+id);
    }
}
