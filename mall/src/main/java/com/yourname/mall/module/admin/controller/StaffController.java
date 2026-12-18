package com.yourname.mall.module.admin.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.admin.dto.StaffCreateDTO;
import com.yourname.mall.module.admin.dto.StaffUpdateDTO;
import com.yourname.mall.module.admin.service.StaffService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class StaffController {
    private final StaffService service;

    @GetMapping("/staff")
    public Result<?> list(@RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.list(keyword,pageNo));
    }

    @PostMapping("/staff")
    public Result<Long> create(@Valid @RequestBody StaffCreateDTO input) {
        return Result.success(service.create(input));
    }

    @PutMapping("/staff/{id}")
    public Result<Void> update(@PathVariable long id,@Valid @RequestBody StaffUpdateDTO input) {
        service.update(id,input);
        return Result.success();
    }

    @GetMapping("/login-events")
    public Result<?> events(@RequestParam(defaultValue="") String keyword,@RequestParam(required=false) Integer success,
                            @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.events(keyword,success,pageNo));
    }
}
