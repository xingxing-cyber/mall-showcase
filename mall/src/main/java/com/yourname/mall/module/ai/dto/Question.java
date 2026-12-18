package com.yourname.mall.module.ai.dto;

import jakarta.validation.constraints.*;

public record Question(@Size(max=64) String sessionKey,
                       @NotBlank(message="请输入问题") @Size(max=500,message="问题不能超过500字") String message,
                       @jakarta.validation.Valid Guide guide) {
    public record Guide(@Positive long id, @Positive int version) {}
}
