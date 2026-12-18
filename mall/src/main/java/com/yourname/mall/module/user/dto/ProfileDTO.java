package com.yourname.mall.module.user.dto;

import jakarta.validation.constraints.*;

public record ProfileDTO(@NotBlank @Size(max=50) String nickname, @Size(max=255) String avatar) {}
