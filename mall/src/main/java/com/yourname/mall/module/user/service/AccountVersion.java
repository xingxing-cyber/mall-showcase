package com.yourname.mall.module.user.service;

import com.yourname.mall.module.user.mapper.AccountVersionMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 改密、禁用后立即注销已签发的登录凭证；重新启用也不恢复旧会话。 */
@Service
@RequiredArgsConstructor
public class AccountVersion {
    private final AccountVersionMapper mapper;

    public long current(long id) {
        return mapper.version(id);
    }

    public boolean active(long id, Number version) {
        return mapper.active(id, version == null ? 0 : version.longValue()) == 1;
    }

    public boolean activeGuest(long id, String name) {
        return mapper.activeGuest(id,name)==1;
    }

    public void invalidate(long id) {
        mapper.invalidate(id);
    }
}
