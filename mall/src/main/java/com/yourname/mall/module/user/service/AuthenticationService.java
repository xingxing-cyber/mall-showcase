package com.yourname.mall.module.user.service;

import com.yourname.mall.module.user.dto.LoginDTO;
import com.yourname.mall.module.user.mapper.LoginEventMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthenticationService {
    private final LoginEventMapper mapper;
    private final UserService userService;

    // 登录事务结束后单独记录结果，失败的登录也要审计。
    public Map<String,Object> login(LoginDTO dto, String userAgent) {
        boolean success = false;
        try {
            var result = userService.login(dto);
            success = true;
            return result;
        } finally {
            // 仅保存归类后的设备信息，不保存完整请求头、密码或令牌。
            String ua = java.util.Objects.toString(userAgent, "");
            String os = ua.contains("Android") ? "Android" : ua.contains("iPhone") || ua.contains("iPad") ? "iOS" :
                    ua.contains("Windows") ? "Windows" : ua.contains("Macintosh") ? "macOS" : ua.contains("Linux") ? "Linux" : "其他";
            String browser = ua.contains("Edg/") ? "Edge" : ua.contains("Chrome/") ? "Chrome" :
                    ua.contains("Firefox/") ? "Firefox" : ua.contains("Safari/") ? "Safari" : "其他客户端";
            mapper.record(dto.getUsername(), success, os+" · "+browser);
        }
    }
}
