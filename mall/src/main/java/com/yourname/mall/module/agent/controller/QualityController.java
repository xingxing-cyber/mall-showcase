package com.yourname.mall.module.agent.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.agent.service.QualityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/agents/quality")
@RequiredArgsConstructor
public class QualityController {
    private final QualityService service;

    @GetMapping
    public Result<?> guides() { return Result.success(service.guides()); }

    @GetMapping("/{agent}")
    public Result<?> compare(@PathVariable long agent,@RequestParam int version,
                             @RequestParam(required=false) Integer baseline,@RequestParam(defaultValue="7") int days) {
        return Result.success(service.compare(agent,version,baseline,days));
    }
}
