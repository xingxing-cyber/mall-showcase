package com.yourname.mall.module.benefit.dto;

import jakarta.validation.constraints.*;

public record CouponToggleDTO(@NotNull Boolean enabled) {}
