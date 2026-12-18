package com.yourname.mall.module.benefit.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CouponCampaignDTO(@NotBlank @Size(max=60) String title, @NotNull @Pattern(regexp="fixed|percent") String kind,
                       @NotNull @PositiveOrZero @Digits(integer=8,fraction=2) BigDecimal threshold,
                       @NotNull @Positive @Digits(integer=8,fraction=2) BigDecimal discount,
                       @NotNull @Min(1) @Max(1000000) Integer quota,
                       @NotNull LocalDateTime starts, @NotNull LocalDateTime ends) {}
