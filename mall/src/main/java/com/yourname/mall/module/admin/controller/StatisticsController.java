package com.yourname.mall.module.admin.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.admin.ExcelExport;
import com.yourname.mall.module.admin.service.StatisticsService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class StatisticsController {
    private final StatisticsService service;

    @GetMapping("/api/admin/statistics")
    public Result<?> summary() {
        return Result.success(service.summary());
    }

    @GetMapping("/api/admin/statistics/period")
    public Result<?> period(@RequestParam(defaultValue="7") int days) {
        return Result.success(service.period(days));
    }

    @GetMapping("/api/admin/statistics/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue="7") int days) {
                return ExcelExport.file("销售日报",service.export(days),"日期","day","销售额（元）","revenue","支付订单","orders",
                "新增买家","buyers","退款笔数","refunds","退款金额（元）","refunded");
    }
}
