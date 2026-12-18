package com.yourname.mall.module.admin.dto;

import jakarta.validation.constraints.*;

public record BannerDTO(@NotNull @Positive Long spuId, @NotBlank @Size(max=60) String title,
                     @NotNull @Size(max=100) String subtitle, @NotNull @Size(max=255) String image,
                     @NotNull @Min(0) @Max(9999) Integer sort, @NotNull Boolean enabled) {}
