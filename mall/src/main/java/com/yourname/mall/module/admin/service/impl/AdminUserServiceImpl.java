package com.yourname.mall.module.admin.service.impl;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.dto.BuyerStatusDTO;
import com.yourname.mall.module.admin.mapper.AdminUserMapper;
import com.yourname.mall.module.admin.service.AdminUserService;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.benefit.service.BenefitService;
import com.yourname.mall.module.user.service.AccountVersion;

import com.yourname.mall.module.demo.service.DemoScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {
    private final AdminUserMapper mapper;
    private final DemoScope scope;
    private final AccountVersion versions;
    private final OperationLog logs;

    @Override
    public PageResult<Map<String,Object>> list(String keyword, int pageNo) {
        var page = PageResult.of(mapper.buyers(PageResult.request(pageNo),"%"+keyword.strip()+"%",scope.buyer()));
        page.records().forEach(row -> row.put("tier",BenefitService.tier(((Number)row.get("growth")).longValue())));
        return page;
    }

    @Override
    public List<Map<String,Object>> export(String keyword) {
        return PageResult.export(mapper.buyers(PageResult.exportRequest(),"%"+keyword.strip()+"%",scope.buyer()));
    }

    @Override
    public List<Map<String,Object>> orders(long id) {
        return mapper.orders(id);
    }

    @Override
    @Transactional
    public void change(long id, BuyerStatusDTO input) {
        if (mapper.updateStatus(input.status(), id)==0)
            throw BusinessException.of(ResultCode.USER_NOT_FOUND,"找不到该买家");
        if (input.status()==1) versions.invalidate(id);
        logs.record("用户",input.status()==1?"禁用买家":"启用买家","买家 #"+id);
    }
}
