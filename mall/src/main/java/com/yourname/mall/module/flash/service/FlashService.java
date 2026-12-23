package com.yourname.mall.module.flash.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.flash.dto.FlashPlan;
import com.yourname.mall.module.flash.mapper.FlashMapper;
import com.yourname.mall.module.flash.mapper.FlashMapper.Outcome;
import com.yourname.mall.module.flash.vo.FlashCard;
import com.yourname.mall.module.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FlashService {
    private final FlashMapper mapper;
    private final FlashGate gate;
    private final OrderService orders;
    private final OperationLog logs;
    private final TransactionTemplate tx;

    private static void check(boolean valid,String message) {
        if (!valid) throw BusinessException.of(ResultCode.PARAM_ERROR,message);
    }

    public record Board(long now,PageResult<FlashCard> page) {}
    public Board list(long user,boolean admin,int pageNo) {
        return new Board(System.currentTimeMillis(),PageResult.of(mapper.cards(PageResult.request(pageNo,12),user,admin)));
    }

    @Transactional
    public long create(FlashPlan plan) {
        var spec=mapper.spec(plan.skuId());
        check(spec!=null && spec.stock()>=plan.quota(),"请选择在售规格，名额不能超过当前库存");
        check(plan.price().compareTo(spec.price())<0,"秒杀价应低于当前规格价");
        long now=System.currentTimeMillis()/1000;
        long start=plan.startsAt()==null ? now : plan.startsAt()/1000;
        check(start>=now && start<=now+90*86400,"请在未来 90 天内开场，或选择立即开始");
        mapper.create(plan.skuId(),spec.price(),plan.price(),plan.quota(),start,start+plan.minutes()*60L);
        long id=mapper.createdId();
        logs.record("限时秒杀","新建活动","活动 #"+id+" · SKU #"+plan.skuId()+" · "+plan.quota()+" 件");
        return id;
    }

    @Transactional
    public void stop(long sale) {
        check(mapper.stop(sale)==1,"活动已结束或不存在");
        logs.record("限时秒杀","停止活动","活动 #"+sale);
    }

    public Outcome result(long sale,long user) {
        var row=mapper.result(sale,user);
        return row==null ? new Outcome("NONE",null,null) : row;
    }

    public Outcome submit(long sale,long user,long address,BigDecimal expected) {
        String token=UUID.randomUUID().toString();
        long code=gate.take(sale,user,token);
        if (code==0) return new Outcome("FULL",null,null);
        if (code==2) return new Outcome("BUSY",null,null);
        if (code!=1) throw BusinessException.of(ResultCode.FAIL,"请稍后再试");
        FlashMapper.Balance committed=null;
        try {
            var previous=mapper.result(sale,user);
            if (previous!=null && !"FAILED".equals(previous.state())) return previous;
            committed=tx.execute(status -> {
                String receiver=orders.receiverSnapshot(user,address);
                check(mapper.hold(sale,expected)==1,"活动未开始、已结束、名额不足或价格不符，请刷新");
                if (previous==null) mapper.enqueue(sale,user,receiver);
                else check(mapper.requeue(sale,user,receiver)==1,"请求已处理，请刷新结果");
                return mapper.balance(sale);
            });
            return new Outcome("QUEUED",null,null);
        } catch (DuplicateKeyException duplicate) {
            // Redis 租约丢失时数据库唯一约束仍然生效，重复预占已随事务回滚。
            return result(sale,user);
        } finally {
            gate.sync(sale,user,token,committed);
        }
    }
}
