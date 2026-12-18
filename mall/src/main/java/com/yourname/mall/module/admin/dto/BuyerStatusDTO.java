package com.yourname.mall.module.admin.dto;

import jakarta.validation.constraints.*;

public record BuyerStatusDTO(@NotNull @Min(0) @Max(1) Integer status) {}
