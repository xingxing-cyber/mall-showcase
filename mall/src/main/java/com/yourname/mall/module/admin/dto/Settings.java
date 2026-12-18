package com.yourname.mall.module.admin.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record Settings(@NotBlank @Size(max=24) String name, @NotNull @Size(max=255) String logo,
                       @NotNull @PositiveOrZero @Digits(integer=6,fraction=2) BigDecimal freight,
                       @NotNull @Min(15) @Max(86400) Long timeoutSeconds) {}
