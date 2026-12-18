package com.yourname.mall.module.user.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.user.dto.LoginDTO;
import com.yourname.mall.module.user.dto.RegisterDTO;
import com.yourname.mall.module.user.service.AuthenticationService;
import com.yourname.mall.module.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "认证", description = "注册与登录")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final AuthenticationService authentication;

    @Operation(summary = "注册")
    @PostMapping("/register")
    public Result<Long> register(@RequestBody @Valid RegisterDTO dto) {
        return Result.success(userService.register(dto));
    }

    @Operation(summary = "登录", description = "返回 token 和用户信息")
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody @Valid LoginDTO dto, jakarta.servlet.http.HttpServletRequest request) {
        return Result.success(authentication.login(dto,request.getHeader("User-Agent")));
    }
}
