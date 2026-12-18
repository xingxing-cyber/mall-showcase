package com.yourname.mall.module.admin.service.impl;

import com.yourname.mall.module.admin.mapper.StatisticsMapper;
import com.yourname.mall.module.admin.service.CatalogService;
import com.yourname.mall.module.admin.service.StatisticsService;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatisticsServiceImpl implements StatisticsService {
    private final StatisticsMapper mapper;

    // 订单、明细分别聚合，避免一单多件时重复累计实付额。排除未支付、取消和退款。
    @Override
    @Transactional(readOnly=true)
    public Map<String,Object> summary() {
        var totals = mapper.totals();
        var units = mapper.units();
        var trend = mapper.weeklyTrend();
        var top = mapper.bestSellers();
        totals.put("refunds",mapper.refunds());
        totals.put("stockAlerts",mapper.stockAlerts(CatalogService.LOW_STOCK));
        return Map.of("totals",totals,"units",units,"trend",trend,"top",top);
    }

    @Override
    @Transactional(readOnly=true)
    public Map<String,Object> period(int days) {
        int length = days==30 ? 30 : 7;
        var trend = trend(length);
        var ranking = mapper.ranking(length-1);
        return Map.of("trend",trend,"top",ranking);
    }

    @Override
    public List<Map<String,Object>> export(int days) {
        return trend(days==30 ? 30 : 7);
    }

    private List<Map<String,Object>> trend(int length) {
        // 日期由数据库计算；零成交日也应展示，并按退款审核日而非原支付日计入退款。
        return mapper.trend(length-1);
    }
}
