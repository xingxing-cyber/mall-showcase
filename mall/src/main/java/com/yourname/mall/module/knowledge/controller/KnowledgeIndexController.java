package com.yourname.mall.module.knowledge.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.knowledge.dto.IndexBuildDTO;
import com.yourname.mall.module.knowledge.dto.KnowledgeSearchDTO;
import com.yourname.mall.module.knowledge.service.KnowledgeIndexService;
import com.yourname.mall.module.knowledge.vo.IndexStatusVO;
import com.yourname.mall.module.knowledge.vo.SearchHitVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/knowledge/{baseId}")
@RequiredArgsConstructor
public class KnowledgeIndexController {
    private final KnowledgeIndexService service;

    @GetMapping("/index")
    public Result<IndexStatusVO> status(@PathVariable long baseId) {
        return Result.success(service.status(baseId));
    }

    @PostMapping("/index")
    public Result<Void> build(@PathVariable long baseId, @Valid @RequestBody IndexBuildDTO input) {
        service.build(baseId,input);
        return Result.success();
    }

    @PostMapping("/search")
    public Result<List<SearchHitVO>> search(@PathVariable long baseId, @Valid @RequestBody KnowledgeSearchDTO input) {
        return Result.success(service.search(baseId,input));
    }
}
