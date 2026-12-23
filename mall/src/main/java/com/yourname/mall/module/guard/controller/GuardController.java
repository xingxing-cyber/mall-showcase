package com.yourname.mall.module.guard.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.guard.service.AiGuard;
import com.yourname.mall.module.guard.service.RequestLimits;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class GuardController {
    private final AiGuard ai;
    private final RequestLimits limits;

    @GetMapping("/ai/quota")
    public Result<?> quota() { return Result.success(ai.quota(UserContext.requireUserId())); }

    @GetMapping("/admin/protection")
    public Result<?> report() { return Result.success(Map.of("ai",ai.report(),"api",limits.report())); }
}
