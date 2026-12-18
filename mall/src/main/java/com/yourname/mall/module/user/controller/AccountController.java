package com.yourname.mall.module.user.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.user.dto.PasswordDTO;
import com.yourname.mall.module.user.dto.ProfileDTO;
import com.yourname.mall.module.user.service.AccountService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class AccountController {
    private final AccountService service;

    @PutMapping("/profile")
    public Result<Void> update(@Valid @RequestBody ProfileDTO profile) {
        service.update(profile);
        return Result.success();
    }

    @PutMapping("/password")
    public Result<Void> password(@Valid @RequestBody PasswordDTO input) {
        service.password(input);
        return Result.success();
    }

    @GetMapping("/summary")
    public Result<?> summary() {
        return Result.success(service.summary());
    }

    @GetMapping("/{kind:favorites|history}")
    public Result<?> marks(@PathVariable String kind) {
        return Result.success(service.marks(kind));
    }

    @GetMapping("/favorites/{id}")
    public Result<Boolean> favorite(@PathVariable long id) {
        return Result.success(service.favorite(id));
    }

    @PutMapping("/{kind:favorites|history}/{id}")
    public Result<Void> mark(@PathVariable String kind,@PathVariable long id) {
        service.mark(kind,id);
        return Result.success();
    }

    @DeleteMapping("/{kind:favorites|history}/{id}")
    public Result<Void> unmark(@PathVariable String kind,@PathVariable long id) {
        service.unmark(kind,id);
        return Result.success();
    }

    @DeleteMapping("/history")
    public Result<Void> clear() {
        service.clear();
        return Result.success();
    }
}
