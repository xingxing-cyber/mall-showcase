package com.yourname.mall.module.admin.service;

import com.yourname.mall.common.result.PageResult;

import java.util.Map;

public interface LogService {
    PageResult<Map<String,Object>> list(String keyword, String module, int pageNo);
}
