package com.yourname.mall.module.admin.service.impl;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.module.admin.mapper.LogMapper;
import com.yourname.mall.module.admin.service.LogService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class LogServiceImpl implements LogService {
    private final LogMapper mapper;

    @Override
    public PageResult<Map<String,Object>> list(String keyword, String module, int pageNo) {
        String term = "%"+keyword.strip()+"%";
        return PageResult.of(mapper.search(PageResult.request(pageNo),module,term));
    }
}
