package com.yourname.mall.module.flash.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.flash.dto.FlashPlan;
import com.yourname.mall.module.flash.service.FlashService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FlashController {
    private final FlashService sales;
    public record Buy(@Positive long addressId,@NotNull @Positive @Digits(integer=8,fraction=2) BigDecimal expectedPrice) {}

    @GetMapping("/flash-sales")
    public Result<?> browse(@RequestParam(defaultValue="1") int pageNo) {
        Long user=UserContext.getUserId();
        return Result.success(sales.list(user==null ? 0 : user,false,pageNo));
    }

    @PostMapping("/flash-sales/{id}/join")
    public Result<?> join(@PathVariable long id,@Valid @RequestBody Buy input) {
        return Result.success(sales.submit(id,UserContext.requireUserId(),input.addressId(),input.expectedPrice()));
    }

    @GetMapping("/flash-sales/{id}/result")
    public Result<?> result(@PathVariable long id) {
        return Result.success(sales.result(id,UserContext.requireUserId()));
    }

    @GetMapping("/admin/flash-sales")
    public Result<?> manage(@RequestParam(defaultValue="1") int pageNo) {
        return Result.success(sales.list(0,true,pageNo));
    }

    @PostMapping("/admin/flash-sales")
    public Result<?> create(@Valid @RequestBody FlashPlan plan) {
        return Result.success(sales.create(plan));
    }

    @PutMapping("/admin/flash-sales/{id}/stop")
    public Result<?> stop(@PathVariable long id) {
        sales.stop(id);
        return Result.success();
    }
}
