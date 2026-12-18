package com.yourname.mall.module.ai.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.ai.dto.RagSettings;
import com.yourname.mall.module.ai.service.RagService;
import com.yourname.mall.module.ai.service.RagEvaluation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/knowledge/rag")
@RequiredArgsConstructor
public class RagController {
    private final RagService service;
    private final RagEvaluation evaluation;

    @PostMapping("/evaluate/{baseId}")
    public Result<RagEvaluation.Report> evaluate(@PathVariable long baseId) {
        return Result.success(evaluation.evaluate(baseId));
    }

    @GetMapping
    public Result<RagSettings> settings() { return Result.success(service.settings()); }

    @PutMapping
    public Result<RagSettings> save(@RequestBody @Valid RagSettings input) {
        return Result.success(service.save(input));
    }

    @GetMapping("/logs")
    public Result<List<Map<String,Object>>> recent() { return Result.success(service.recent()); }
}
