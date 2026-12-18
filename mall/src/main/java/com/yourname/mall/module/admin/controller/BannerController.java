package com.yourname.mall.module.admin.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.admin.dto.BannerDTO;
import com.yourname.mall.module.admin.service.BannerService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/banners")
@RequiredArgsConstructor
public class BannerController {
    private final BannerService service;

    @GetMapping
    public Result<?> list() {
        return Result.success(service.list());
    }

    @PostMapping
    public Result<Long> create(@RequestBody @Valid BannerDTO b) {
        return Result.success(service.create(b));
    }

    @PutMapping("/{id}")
    public Result<Void> edit(@PathVariable long id,@RequestBody @Valid BannerDTO b) {
        service.edit(id,b);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable long id) {
        service.delete(id);
        return Result.success();
    }
}
