package com.yourname.mall.module.admin.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.admin.dto.Settings;
import com.yourname.mall.module.admin.service.StoreSettings;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class StoreController {
    private final StoreSettings store;

    @GetMapping("/api/store")
    public Result<?> read() { return Result.success(store.current()); }

    @PutMapping("/api/admin/store")
    public Result<?> save(@Valid @RequestBody Settings input) {
        store.save(input);
        return read();
    }
}
