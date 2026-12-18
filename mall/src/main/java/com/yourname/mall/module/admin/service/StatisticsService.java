package com.yourname.mall.module.admin.service;

import java.util.List;
import java.util.Map;

public interface StatisticsService {
    Map<String,Object> summary();
    Map<String,Object> period(int days);
    List<Map<String,Object>> export(int days);
}
