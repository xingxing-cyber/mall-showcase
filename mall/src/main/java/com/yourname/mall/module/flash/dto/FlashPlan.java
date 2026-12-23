package com.yourname.mall.module.flash.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record FlashPlan(@Positive long skuId, @NotNull @DecimalMin("0.01") @Digits(integer=8,fraction=2) BigDecimal price,
                        @Min(1) @Max(10000) int quota, @Positive Long startsAt,
                        @Min(1) @Max(10080) int minutes) {}
