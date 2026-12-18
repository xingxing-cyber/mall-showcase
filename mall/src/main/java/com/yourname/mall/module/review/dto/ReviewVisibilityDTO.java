package com.yourname.mall.module.review.dto;

import jakarta.validation.constraints.*;

public record ReviewVisibilityDTO(@NotNull Boolean hidden) {}
