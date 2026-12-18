package com.yourname.mall.module.admin.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.dto.StaffCreateDTO;
import com.yourname.mall.module.admin.dto.StaffUpdateDTO;
import com.yourname.mall.module.admin.mapper.StaffMapper;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.admin.service.StaffService;
import com.yourname.mall.module.user.entity.User;
import com.yourname.mall.module.user.mapper.UserMapper;
import com.yourname.mall.module.user.service.AccountVersion;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StaffServiceImpl implements StaffService {
    private final StaffMapper mapper;
    private final OperationLog logs;
    private final UserMapper users;
    private final PasswordEncoder encoder;
    private final AccountVersion versions;

    // 仅允许分配固定业务岗位，保留账号不属于 staff_role，不能通过此接口修改。

    @Override
    public PageResult<Map<String,Object>> list(String keyword, int pageNo) {
        String term = "%"+keyword.strip()+"%";
        return PageResult.of(mapper.listStaff(PageResult.request(pageNo),term));
    }

    @Override
    @Transactional
    public Long create(StaffCreateDTO input) {
        if ("admin".equalsIgnoreCase(input.username())) throw BusinessException.of(ResultCode.PARAM_ERROR,"账号已保留");
        if (input.password().getBytes(StandardCharsets.UTF_8).length>72)
            throw BusinessException.of(ResultCode.PARAM_ERROR,"密码不能超过 72 字节");
        User user = new User();
        user.setUsername(input.username());
        user.setNickname(input.nickname().strip());
        user.setPassword(encoder.encode(input.password()));
        user.setStatus(0);
        try { users.insert(user); }
        catch (DuplicateKeyException e) { throw BusinessException.of(ResultCode.USERNAME_EXISTS,"账号已存在"); }
        mapper.assign(user.getId(), input.role().name());
        logs.record("管理员","新增管理员","账号 #"+user.getId()+" · "+input.role());
        return user.getId();
    }

    @Override
    @Transactional
    public void update(long id, StaffUpdateDTO input) {
        if (mapper.lockStaff(id).isEmpty()) throw BusinessException.of(ResultCode.PARAM_ERROR,"该账号不可修改");
        mapper.changeRole(input.role().name(), id);
        mapper.setStatus(input.status(), id);
        versions.invalidate(id);
        logs.record("管理员","更新岗位与状态","账号 #"+id+" · "+input.role()+(input.status()==0?" · 启用":" · 禁用"));
    }

    @Override
    public PageResult<Map<String,Object>> events(String keyword, Integer success, int pageNo) {
        String term = "%"+keyword.strip()+"%";
        return PageResult.of(mapper.events(PageResult.request(pageNo),term,success));
    }
}
