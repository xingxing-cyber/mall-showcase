package com.yourname.mall.module.message.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.message.service.DeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/deliveries")
@RequiredArgsConstructor
public class DeliveryController {
    private final DeliveryService service;

    @GetMapping
    public Result<?> list(@RequestParam(required=false) String state,@RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.list(state,pageNo));
    }

    @PostMapping("/{id}/retry")
    public Result<Void> retry(@PathVariable long id,@RequestParam int replays) {
        service.replay(id,replays);
        return Result.success();
    }
}
