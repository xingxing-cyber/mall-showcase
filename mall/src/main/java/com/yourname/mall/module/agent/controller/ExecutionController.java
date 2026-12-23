package com.yourname.mall.module.agent.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.agent.service.ExecutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/agents/executions")
@RequiredArgsConstructor
public class ExecutionController {
    private final ExecutionService service;

    @GetMapping
    public Result<?> list(@RequestParam(defaultValue="1") int pageNo, @RequestParam(required=false) Long id,
                          @RequestParam(required=false) Long agent, @RequestParam(required=false) Integer days,
                          @RequestParam(required=false) Integer version,
                          @RequestParam(required=false) String result, @RequestParam(required=false) String plan) {
        return Result.success(service.list(pageNo,id,agent,days,version,result,plan));
    }

    @GetMapping("/{id}")
    public Result<?> detail(@PathVariable long id) { return Result.success(service.detail(id)); }
}
