package com.yourname.mall.module.user.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.media.service.ImageOwnership;
import com.yourname.mall.module.user.dto.PasswordDTO;
import com.yourname.mall.module.user.dto.ProfileDTO;
import com.yourname.mall.module.user.mapper.AccountMapper;
import com.yourname.mall.module.user.service.AccountService;
import com.yourname.mall.module.user.service.AccountVersion;
import com.yourname.mall.module.user.service.UserService;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AccountServiceImpl implements AccountService {
    private final AccountMapper mapper;
    private final ImageOwnership media;
    private final PasswordEncoder encoder;
    private final AccountVersion versions;
    private final UserService accounts;

    @Override
    public void update(ProfileDTO profile) {
        if (profile.avatar() != null && !profile.avatar().isBlank()) media.requireOwned(profile.avatar());
        mapper.updateProfile(profile.nickname().strip(), profile.avatar(), UserContext.requireUserId());
    }

    @Override
    @Transactional
    public void password(PasswordDTO input) {
        long id = UserContext.requireUserId();
        boolean staff = !"USER".equals(accounts.getById(id).getRole());
        if ((staff && input.newPassword().length()<12) || (!staff && input.newPassword().length()>32))
            throw BusinessException.of(ResultCode.PARAM_ERROR,staff?"管理员密码至少 12 位":"买家密码最多 32 位");
        String hash = mapper.lockPassword(id);
        if (!encoder.matches(input.currentPassword(),hash)) throw BusinessException.of(ResultCode.PASSWORD_ERROR,"原密码不正确");
        if (input.newPassword().getBytes(StandardCharsets.UTF_8).length > 72 || encoder.matches(input.newPassword(),hash)) {
            throw BusinessException.of(ResultCode.PARAM_ERROR,"请使用不同的新密码，长度不超过 72 字节");
        }
        mapper.changePassword(encoder.encode(input.newPassword()), id);
        versions.invalidate(id);
    }

    @Override
    public List<Map<String,Object>> summary() {
        return mapper.summary(UserContext.requireUserId());
    }

    @Override
    public List<Map<String,Object>> marks(String kind) {
        return mapper.marks(UserContext.requireUserId(), kind);
    }

    @Override
    public Boolean favorite(long id) {
        return mapper.favorite(UserContext.requireUserId(), id) == 1;
    }

    @Override
    public void mark(String kind, long id) {
        if (mapper.mark(UserContext.requireUserId(), kind, id) == 0) {
            throw BusinessException.of(ResultCode.PRODUCT_NOT_FOUND,"商品不存在或已下架");
        }
    }

    @Override
    public void unmark(String kind, long id) {
        mapper.unmark(UserContext.requireUserId(), kind, id);
    }

    @Override
    public void clear() {
        mapper.clearHistory(UserContext.requireUserId());
    }
}
