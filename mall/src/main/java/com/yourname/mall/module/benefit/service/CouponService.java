package com.yourname.mall.module.benefit.service;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.module.benefit.dto.CouponCampaignDTO;
import com.yourname.mall.module.benefit.dto.CouponToggleDTO;

import java.util.Map;

public interface CouponService {
    PageResult<Map<String,Object>> list(boolean mine, int pageNo);
    PageResult<Map<String,Object>> management(int pageNo);
    void create(CouponCampaignDTO input);
    void toggle(long id, CouponToggleDTO input);
    void claim(long id);
    void issue(long id, long user);
}
