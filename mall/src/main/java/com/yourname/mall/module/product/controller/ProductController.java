package com.yourname.mall.module.product.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.product.service.ProductService;
import com.yourname.mall.module.product.vo.ProductDetailVO;
import com.yourname.mall.module.product.vo.ProductPageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "商品")
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @Operation(summary = "商品列表", description = "支持分页、分类、关键词、排序")
    @GetMapping
    public Result<ProductPageVO> page(
            @RequestParam(defaultValue = "1") long pageNo,
            @RequestParam(defaultValue = "10") long pageSize,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) String feature,
            @RequestParam(required = false) String sortBy) {
        return Result.success(productService.page(pageNo, pageSize, categoryId, keyword, sortBy, kind, feature));
    }

    @Operation(summary = "商品详情", description = "含全部 SKU")
    @GetMapping("/{spuId}")
    public Result<ProductDetailVO> detail(@PathVariable Long spuId) {
        return Result.success(productService.detail(spuId));
    }
}
