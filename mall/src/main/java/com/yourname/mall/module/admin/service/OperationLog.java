package com.yourname.mall.module.admin.service;

import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.admin.mapper.OperationLogMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 只记录已提交的管理操作，不保存请求体、账号密码、地址或运单内容。 */
@Service
@RequiredArgsConstructor
public class OperationLog {
    private final OperationLogMapper mapper;

    @Transactional(propagation=Propagation.MANDATORY)
    public void record(String module, String action, String target) {
        mapper.record(module, action, target, UserContext.requireUserId());
    }
}
