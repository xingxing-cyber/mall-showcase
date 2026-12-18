package com.yourname.mall.module.admin.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.admin.ExcelExport;
import com.yourname.mall.module.admin.service.CatalogService;
import com.yourname.mall.module.admin.service.CatalogService.*;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class CatalogController {
    private final CatalogService catalog;

    @PostMapping("/categories")
    public Result<Long> addCategory(@RequestBody @Valid CategoryInput input) {
        return Result.success(catalog.saveCategory(null,input));
    }

    @PutMapping("/categories/{id}")
    public Result<Long> editCategory(@PathVariable long id, @RequestBody @Valid CategoryInput input) {
        return Result.success(catalog.saveCategory(id,input));
    }

    @DeleteMapping("/categories/{id}")
    public Result<Void> deleteCategory(@PathVariable long id) {
        catalog.deleteCategory(id);
        return Result.success();
    }

    @GetMapping("/products")
    public Result<?> products(@RequestParam(defaultValue="1") int pageNo,
                              @RequestParam(defaultValue="") String keyword, @RequestParam(required=false) Integer status) {
        return Result.success(catalog.products(keyword,status,pageNo));
    }

    @GetMapping("/products/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue="") String keyword,@RequestParam(required=false) Integer status) {
        return ExcelExport.file("商品",catalog.exportProducts(keyword,status),"商品编号","id","名称","name","分类","categoryName",
                "起售价（元）","price","销量","sales","总库存","stock","最低规格库存","minStock","状态","statusName");
    }

    @GetMapping("/inventory")
    public Result<?> inventory(@RequestParam(defaultValue="1") int pageNo,@RequestParam(defaultValue="") String keyword,
                               @RequestParam(defaultValue="all") String level,@RequestParam(required=false) Long productId,
                               @RequestParam(required=false) Integer status) {
        return Result.success(catalog.inventory(keyword,level,productId,status,pageNo));
    }

    @PutMapping("/inventory")
    public Result<Void> stock(@Valid @RequestBody StockBatch input) {
        catalog.changeStock(input);
        return Result.success();
    }

    @PutMapping("/products/status")
    public Result<Void> status(@Valid @RequestBody StatusBatch input) {
        catalog.changeStatus(input);
        return Result.success();
    }

    @GetMapping("/products/{id}")
    public Result<?> detail(@PathVariable long id) {
        return Result.success(catalog.detail(id));
    }

    @PostMapping("/products")
    public Result<Long> addProduct(@RequestBody @Valid ProductInput input) {
        return Result.success(catalog.saveProduct(null,input));
    }

    @PutMapping("/products/{id}")
    public Result<Long> editProduct(@PathVariable long id, @RequestBody @Valid ProductInput input) {
        return Result.success(catalog.saveProduct(id,input));
    }

    @DeleteMapping("/products/{id}")
    public Result<Void> deleteProduct(@PathVariable long id) {
        catalog.deleteProduct(id);
        return Result.success();
    }
}
