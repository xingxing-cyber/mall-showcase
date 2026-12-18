package com.yourname.mall.module.review.dto;

import jakarta.validation.constraints.*;

import java.util.List;

public record ReviewDTO(@NotNull @Positive Long orderItemId, @NotNull @Min(1) @Max(5) Integer rating,
                     @NotBlank @Size(max=500) String content, @Size(max=3) List<@NotNull String> images) {}
