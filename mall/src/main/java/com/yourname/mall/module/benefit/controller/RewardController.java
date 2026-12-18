package com.yourname.mall.module.benefit.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.benefit.service.RewardService;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RewardController {
    private final RewardService service;

    @PostMapping("/benefits/check-in")
    public Result<Void> checkIn() {
        service.checkIn();
        return Result.success();
    }

    @GetMapping("/benefits")
    public Result<?> mine(@RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.mine(pageNo));
    }

    @GetMapping("/admin/benefits/{id}")
    public Result<?> member(@PathVariable long id,@RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.member(id,pageNo));
    }
}
