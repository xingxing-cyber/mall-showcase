package com.yourname.mall.module.benefit.service.impl;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.benefit.dto.CouponCampaignDTO;
import com.yourname.mall.module.benefit.dto.CouponToggleDTO;
import com.yourname.mall.module.benefit.mapper.CouponMapper;
import com.yourname.mall.module.benefit.service.CouponService;
import com.yourname.mall.module.message.service.OrderMessages;

import com.yourname.mall.module.demo.service.DemoScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static com.yourname.mall.module.benefit.service.BenefitService.check;

@Service
@RequiredArgsConstructor
public class CouponServiceImpl implements CouponService {
    private final CouponMapper mapper;
    private final DemoScope scope;
    private final OperationLog logs;
    private final OrderMessages messages;

    @Override
    public PageResult<Map<String,Object>> list(boolean mine, int pageNo) {
        return PageResult.of(mapper.available(PageResult.request(pageNo,12),UserContext.requireUserId(),mine));
    }

    @Override
    public PageResult<Map<String,Object>> management(int pageNo) {
        return PageResult.of(mapper.management(PageResult.request(pageNo),scope.buyer()));
    }

    @Override
    @Transactional
    public void create(CouponCampaignDTO input) {
        check(input.starts().getYear()>=1000 && input.ends().getYear()<=9999 && input.starts().withNano(0).isBefore(input.ends().withNano(0)) &&
                input.ends().withNano(0).isAfter(mapper.now()),"请检查活动有效期，结束时间须晚于当前时间和开始时间");
        if (input.kind().equals("percent")) check(input.discount().stripTrailingZeros().scale()<=0 && input.discount().intValue()<100,"折扣应为 1 至 99 的整数百分比");
        mapper.create(
                input.title().strip(), input.kind(), input.threshold(), input.discount(),
                input.quota(), input.starts().withNano(0), input.ends().withNano(0));
        logs.record("优惠券","创建活动","活动 #"+mapper.lastId());
    }

    @Override
    @Transactional
    public void toggle(long id, CouponToggleDTO input) {
        check(mapper.setEnabled(input.enabled(), id)==1,"活动不存在或已结束");
        logs.record("优惠券",input.enabled()?"恢复发放":"暂停发放","活动 #"+id);
    }

    @Override
    @Transactional
    public void claim(long id) {
        grant(id,UserContext.requireUserId());
    }

    @Override
    @Transactional
    public void issue(long id, long user) {
        check(!mapper.lockBuyer(user).isEmpty(),"买家不存在或已禁用");
        grant(id,user);
        String title = mapper.title(id);
        messages.send(id+":"+user,user,null,"coupon","收到一张优惠券","「"+title+"」已放入你的券包，请在有效期内使用。");
        logs.record("优惠券","定向发券","活动 #"+id+" · 买家 #"+user);
    }

    private void grant(long id,long user) {
        // 两个渠道共用同一个条件扣额；重复领取会回滚名额。
        check(mapper.claim(id)==1,"活动不在发放期或优惠券已领完");
        check(mapper.lockClaim(user, id).isEmpty(),"每个活动限领一次");
        mapper.grant(user, id);
    }
}
