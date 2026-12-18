package com.yourname.mall.module.user.dto;

import jakarta.validation.constraints.*;

public record PasswordDTO(@NotBlank String currentPassword, @NotBlank @Size(min=6,max=72) String newPassword) {}
