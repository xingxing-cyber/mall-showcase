package com.yourname.mall.module.knowledge.controller;

import com.yourname.mall.common.result.PageResult;
import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.knowledge.dto.DocumentToggleDTO;
import com.yourname.mall.module.knowledge.dto.KnowledgeBaseDTO;
import com.yourname.mall.module.knowledge.service.KnowledgeDocumentService;
import com.yourname.mall.module.knowledge.service.KnowledgeService;
import com.yourname.mall.module.knowledge.vo.ChunkVO;
import com.yourname.mall.module.knowledge.vo.DocumentVO;
import com.yourname.mall.module.knowledge.vo.KnowledgeBaseVO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/admin/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {
    private final KnowledgeService bases;
    private final KnowledgeDocumentService documents;

    @GetMapping
    public Result<List<KnowledgeBaseVO>> list() {
        return Result.success(bases.list());
    }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody KnowledgeBaseDTO base) {
        return Result.success(bases.save(null,base));
    }

    @PutMapping("/{id}")
    public Result<Long> edit(@PathVariable long id, @Valid @RequestBody KnowledgeBaseDTO base) {
        return Result.success(bases.save(id,base));
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteBase(@PathVariable long id) {
        bases.deleteBase(id);
        return Result.success();
    }

    @GetMapping("/{id}/documents")
    public Result<PageResult<DocumentVO>> documents(@PathVariable long id, @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(documents.documents(id,pageNo));
    }

    @PostMapping("/{id}/documents")
    public Result<Long> upload(@PathVariable long id, @RequestParam MultipartFile file) throws IOException {
        return Result.success(documents.upload(id,file));
    }

    @GetMapping("/documents/{id}/chunks")
    public Result<PageResult<ChunkVO>> chunks(@PathVariable long id, @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(documents.chunks(id,pageNo));
    }

    @PutMapping("/documents/{id}")
    public Result<Void> toggle(@PathVariable long id, @Valid @RequestBody DocumentToggleDTO toggle) {
        documents.toggle(id,toggle.enabled());
        return Result.success();
    }

    @PostMapping("/documents/{id}/retry")
    public Result<Void> retry(@PathVariable long id) {
        documents.retry(id);
        return Result.success();
    }

    @PostMapping("/documents/{id}/resplit")
    public Result<Void> resplit(@PathVariable long id) {
        documents.resplit(id);
        return Result.success();
    }

    @DeleteMapping("/documents/{id}")
    public Result<Void> deleteDocument(@PathVariable long id) {
        documents.deleteDocument(id);
        return Result.success();
    }
}
