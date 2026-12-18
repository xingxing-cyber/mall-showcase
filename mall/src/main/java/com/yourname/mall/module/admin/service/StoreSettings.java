package com.yourname.mall.module.admin.service;

import com.yourname.mall.module.admin.dto.Settings;
import com.yourname.mall.module.admin.mapper.StoreSettingsMapper;
import com.yourname.mall.module.media.service.ImageOwnership;
import com.yourname.mall.module.order.config.OrderProperties;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class StoreSettings {
    private final StoreSettingsMapper mapper;
    private final OrderProperties defaults;
    private final ImageOwnership media;
    private final OperationLog logs;

    public Settings current() {
        return Optional.ofNullable(mapper.current()).orElseGet(()->new Settings("优选商城","",BigDecimal.ZERO,defaults.getTimeoutSeconds()));
    }

    @Transactional
    public void save(Settings s) {
        if (!s.logo().isEmpty()) media.requireOwned(s.logo());
        mapper.save(s.name().strip(), s.logo(), s.freight(), s.timeoutSeconds());
        logs.record("系统设置","更新商城设置","商城名称、Logo、运费及支付时限");
    }
}
