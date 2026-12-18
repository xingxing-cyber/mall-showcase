package com.yourname.mall.module.benefit.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.benefit.dto.CouponCampaignDTO;
import com.yourname.mall.module.benefit.dto.CouponToggleDTO;
import com.yourname.mall.module.benefit.service.CouponService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CouponController {
    private final CouponService service;

    @GetMapping("/coupons")
    public Result<?> list(@RequestParam(defaultValue="false") boolean mine, @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.list(mine,pageNo));
    }

    @GetMapping("/admin/coupons")
    public Result<?> management(@RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.management(pageNo));
    }

    @PostMapping("/admin/coupons")
    public Result<Void> create(@Valid @RequestBody CouponCampaignDTO input) {
        service.create(input);
        return Result.success();
    }

    @PutMapping("/admin/coupons/{id}")
    public Result<Void> toggle(@PathVariable long id,@Valid @RequestBody CouponToggleDTO input) {
        service.toggle(id,input);
        return Result.success();
    }

    @PostMapping("/coupons/{id}/claim")
    public Result<Void> claim(@PathVariable long id) {
        service.claim(id);
        return Result.success();
    }

    @PostMapping("/admin/coupons/{id}/grant/{user}")
    public Result<Void> issue(@PathVariable long id,@PathVariable long user) {
        service.issue(id,user);
        return Result.success();
    }
}
