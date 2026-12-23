package com.yourname.mall.module.demo.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.demo.service.DemoReplay;
import com.yourname.mall.module.demo.service.DemoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/demo")
@RequiredArgsConstructor
public class DemoController {
    private final DemoService demo;
    private final DemoReplay replay;

    @GetMapping("/status")
    public Result<Boolean> status() { return Result.success(demo.enabled()); }

    @PostMapping("/guest")
    public Result<?> guest() { return Result.success(demo.guest()); }

    @GetMapping("/overview")
    public Result<?> overview() { return Result.success(demo.overview()); }

    @PostMapping("/replay")
    public Result<?> replay(@RequestParam(defaultValue="6400") int budget) {
        return Result.success(replay.run(UserContext.requireUserId(),budget));
    }
}
