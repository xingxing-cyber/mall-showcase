package com.yourname.mall.module.demo.service;

import com.yourname.mall.common.util.UserContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 只有普通站的后台可做全量查询。演示站的主体从认证上下文读取，缺失身份时拒绝查询。 */
@Service
public class DemoScope {
    @Value("${mall.demo.enabled:false}") private boolean enabled;

    public Long buyer() {
        return enabled ? UserContext.requireUserId() : null;
    }
}
