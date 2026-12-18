package com.yourname.mall.module.media.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.media.mapper.ImageOwnershipMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ImageOwnership {
    private final ImageOwnershipMapper mapper;

    public void requireOwned(String url) {
        if (url == null || !url.matches("/api/media/[a-f0-9-]{36}") || mapper.owned(url.substring("/api/media/".length()), UserContext.requireUserId()) != 1) {
            throw BusinessException.of(ResultCode.PARAM_ERROR,"请使用自己上传的图片");
        }
    }

}
