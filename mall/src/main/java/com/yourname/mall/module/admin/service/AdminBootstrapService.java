package com.yourname.mall.module.admin.service;

import com.yourname.mall.module.admin.mapper.AdminBootstrapMapper;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminBootstrapService {
    private final AdminBootstrapMapper mapper;
    private final PasswordEncoder encoder;

    public void initialize(String password) {
        if (password.isBlank()) return;
        if (password.length() < 12 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("管理员初始密码至少 12 字符，最多 72 字节");
        }
        // 已设置过密码的账号不随环境变量变化而被覆盖。
        String hash = encoder.encode(password);
        mapper.initialize(hash, "$2a$10$N.ZOn9G5cXEBvSPwYHqTQeZzKQvVZ1wJ1pJkZ5xZ5Z5Z5Z5Z5Z5Zu");
    }
}
