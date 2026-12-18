package com.yourname.mall.module.user.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.user.dto.AddressDTO;
import com.yourname.mall.module.user.entity.UserAddress;
import com.yourname.mall.module.user.service.AddressService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
public class AddressController {
    private final AddressService service;

    @GetMapping
    public Result<List<UserAddress>> list() {
        return Result.success(service.list());
    }

    @PostMapping
    public Result<Long> add(@Valid @RequestBody AddressDTO input) {
        return Result.success(service.add(input));
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable long id, @Valid @RequestBody AddressDTO input) {
        service.update(id,input);
        return Result.success();
    }

    @PutMapping("/{id}/default")
    public Result<Void> setDefault(@PathVariable long id) {
        service.setDefault(id);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable long id) {
        service.delete(id);
        return Result.success();
    }
}
