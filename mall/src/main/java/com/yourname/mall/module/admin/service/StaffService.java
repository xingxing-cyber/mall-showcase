package com.yourname.mall.module.admin.service;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.module.admin.dto.StaffCreateDTO;
import com.yourname.mall.module.admin.dto.StaffUpdateDTO;

import java.util.Map;

public interface StaffService {
    PageResult<Map<String,Object>> list(String keyword, int pageNo);
    Long create(StaffCreateDTO input);
    void update(long id, StaffUpdateDTO input);
    PageResult<Map<String,Object>> events(String keyword, Integer success, int pageNo);
}
