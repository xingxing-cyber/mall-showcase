package com.yourname.mall.module.benefit.service.impl;

import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.benefit.mapper.RewardMapper;
import com.yourname.mall.module.benefit.service.BenefitService;
import com.yourname.mall.module.benefit.service.RewardService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class RewardServiceImpl implements RewardService {
    private final RewardMapper mapper;
    private final BenefitService benefits;

    @Override
    public void checkIn() {
        benefits.checkIn(UserContext.requireUserId());
    }

    @Override
    @Transactional(readOnly=true)
    public Map<String,Object> mine(int pageNo) {
        return details(UserContext.requireUserId(),pageNo);
    }

    @Override
    @Transactional(readOnly=true)
    public Map<String,Object> member(long id, int pageNo) {
        return details(id,pageNo);
    }

    private Map<String,Object> details(long user,int pageNo) {
        var account = benefits.account(user,false);
        var rows = mapper.ledger(user, 15L*(Math.max(1,pageNo)-1));
        return Map.of("account",account,"tier",BenefitService.tier(account.growth()),"tiers",BenefitService.TIERS,
                "checkInPoints",BenefitService.CHECK_IN,"records",rows,"total",mapper.ledgerCount(user),
                "couponCount",mapper.couponCount(user));
    }
}
