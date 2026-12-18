package com.yourname.mall.module.admin.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.dto.BannerDTO;
import com.yourname.mall.module.admin.mapper.BannerMapper;
import com.yourname.mall.module.admin.service.BannerService;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.media.service.ImageOwnership;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BannerServiceImpl implements BannerService {
    private final BannerMapper mapper;
    private final ImageOwnership media;
    private final OperationLog logs;

    @Override
    public List<Map<String,Object>> list() {
        return mapper.list();
    }

    private void validate(BannerDTO b) {
        if (!b.image().isEmpty()) media.requireOwned(b.image());
        if (b.enabled() && mapper.available(b.spuId())!=1) throw BusinessException.of(ResultCode.PARAM_ERROR,"请选择在售商品");
    }

    @Override
    @Transactional
    public Long create(BannerDTO b) {
        validate(b);
        mapper.create(b.spuId(), b.title().strip(), b.subtitle().strip(), b.image(), b.sort(), b.enabled());
        Long id = mapper.lastId();
        logs.record("轮播图","新增轮播图","轮播 #"+id+" · 商品 #"+b.spuId());
        return id;
    }

    @Override
    @Transactional
    public void edit(long id, BannerDTO b) {
        validate(b);
        if (mapper.edit(b.spuId(), b.title().strip(), b.subtitle().strip(), b.image(), b.sort(), b.enabled(), id)!=1) throw missing();
        logs.record("轮播图",b.enabled()?"更新轮播图 · 启用":"更新轮播图 · 停用","轮播 #"+id+" · 商品 #"+b.spuId());
    }

    @Override
    @Transactional
    public void delete(long id) {
        if (mapper.delete(id)!=1) throw missing();
        logs.record("轮播图","删除轮播图","轮播 #"+id);
    }

    private BusinessException missing() { return BusinessException.of(ResultCode.NOT_FOUND,"轮播图不存在"); }
}
