package com.yourname.mall.module.user.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.common.util.UserContext;
import com.yourname.mall.module.user.service.UserService;
import com.yourname.mall.module.user.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户", description = "个人信息")
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "获取当前登录用户信息")
    @GetMapping("/info")
    public Result<UserVO> info() {
        return Result.success(userService.getById(UserContext.requireUserId()));
    }
}
