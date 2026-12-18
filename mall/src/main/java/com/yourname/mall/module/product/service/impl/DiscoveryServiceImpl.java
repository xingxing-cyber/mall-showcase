package com.yourname.mall.module.product.service.impl;

import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.product.mapper.DiscoveryMapper;
import com.yourname.mall.module.product.service.DiscoveryService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class DiscoveryServiceImpl implements DiscoveryService {
    private final DiscoveryMapper mapper;

    @Override
    public Map<String,Object> discover() {
        var banners = mapper.banners();
        var hot = mapper.hot();
        var fresh = mapper.fresh();
        // 未配置轮播时保持原首页精选；手动停用全部轮播则不显示。
        if (banners.isEmpty() && mapper.bannerCount()==0) {
            banners = hot.stream().filter(p -> p.get("mainImage")!=null && !p.get("mainImage").toString().isBlank()).limit(3).toList();
        }
        Long user = UserContext.getUserId();
        var personal = user==null ? hot : mapper.personal(user);
        return Map.of("banners",banners,"hot",hot,"fresh",fresh,"personal",personal);
    }
}
