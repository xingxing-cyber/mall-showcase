package com.yourname.mall.module.admin.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.admin.service.LogService;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/logs")
public class LogController {
    private final LogService service;

    @GetMapping
    public Result<?> list(@RequestParam(defaultValue="") String keyword, @RequestParam(defaultValue="") String module,
                          @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.list(keyword,module,pageNo));
    }
}
