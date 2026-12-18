package com.yourname.mall.module.product.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.product.service.DiscoveryService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class DiscoveryController {
    private final DiscoveryService service;

    @GetMapping("/api/products/discovery")
    public ResponseEntity<?> discover() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Result.success(service.discover()));
    }
}
