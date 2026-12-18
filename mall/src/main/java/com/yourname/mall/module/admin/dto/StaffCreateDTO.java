package com.yourname.mall.module.admin.dto;

import jakarta.validation.constraints.*;

public record StaffCreateDTO(@NotBlank @Pattern(regexp="[A-Za-z0-9_]{3,20}",message="账号为 3–20 位字母、数字或下划线") String username,
                     @NotBlank @Size(max=50) String nickname, @NotNull StaffRole role,
                     @NotBlank @Size(min=12,max=72,message="密码至少 12 位") String password) {
    @Override public String toString() { return "StaffCreateDTO[redacted]"; }
}
