package com.yourname.mall.module.admin.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.admin.ExcelExport;
import com.yourname.mall.module.admin.dto.BuyerStatusDTO;
import com.yourname.mall.module.admin.service.AdminUserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {
    private final AdminUserService service;

    @GetMapping
    public Result<?> list(@RequestParam(defaultValue="") String keyword, @RequestParam(defaultValue="1") int pageNo) {
        return Result.success(service.list(keyword,pageNo));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue="") String keyword) {
                return ExcelExport.file("买家",service.export(keyword),"编号","id","用户名","username","昵称","nickname",
                "注册时间","createTime","订单数","orderCount","状态","statusName","积分","points","成长值","growth");
    }

    @GetMapping("/{id}/orders")
    public Result<?> orders(@PathVariable long id) {
        return Result.success(service.orders(id));
    }

    @PutMapping("/{id}/status")
    public Result<Void> change(@PathVariable long id, @Valid @RequestBody BuyerStatusDTO input) {
        service.change(id,input);
        return Result.success();
    }
}
