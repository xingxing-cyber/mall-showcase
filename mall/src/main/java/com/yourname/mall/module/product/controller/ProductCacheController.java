package com.yourname.mall.module.product.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.product.service.ProductCache;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/product-cache")
public class ProductCacheController {
    private final ProductCache cache;

    @GetMapping
    public Result<?> report() { return Result.success(cache.report()); }

    @DeleteMapping("/local")
    public Result<?> clearLocal() {
        cache.clearLocal();
        return Result.success();
    }
}
