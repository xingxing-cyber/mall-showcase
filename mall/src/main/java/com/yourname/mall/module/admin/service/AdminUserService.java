package com.yourname.mall.module.admin.service;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.module.admin.dto.BuyerStatusDTO;

import java.util.List;
import java.util.Map;

public interface AdminUserService {
    PageResult<Map<String,Object>> list(String keyword, int pageNo);
    List<Map<String,Object>> export(String keyword);
    List<Map<String,Object>> orders(long id);
    void change(long id, BuyerStatusDTO input);
}
