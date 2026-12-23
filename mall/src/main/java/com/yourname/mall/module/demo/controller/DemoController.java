package com.yourname.mall.module.demo.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.demo.service.DemoReplay;
import com.yourname.mall.module.demo.service.DemoService;
import com.yourname.mall.module.agent.dto.ToolCall;
import jakarta.validation.Valid;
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

    @GetMapping("/orders/{no}")
    public Result<?> detail(@PathVariable String no) { return Result.success(demo.detail(no)); }

    @GetMapping("/users/{id}/orders")
    public Result<?> transactions(@PathVariable long id) { return Result.success(demo.transactions(id)); }

    @GetMapping("/benefits/{id}")
    public Result<?> ledger(@PathVariable long id,@RequestParam(defaultValue="1") int pageNo) {
        return Result.success(demo.ledger(id,pageNo));
    }

    @GetMapping("/example-run")
    public Result<?> exampleRun() { return Result.success(demo.exampleRun()); }

    @GetMapping("/tools")
    public Result<?> tools() { return Result.success(demo.catalog()); }

    @PostMapping("/tools/test")
    public Result<?> test(@Valid @RequestBody ToolCall call) {
        return Result.success(demo.test(UserContext.requireUserId(),call));
    }

    @PostMapping("/replay")
    public Result<?> replay(@RequestParam(defaultValue="6400") int budget) {
        return Result.success(replay.run(UserContext.requireUserId(),budget));
    }
}
