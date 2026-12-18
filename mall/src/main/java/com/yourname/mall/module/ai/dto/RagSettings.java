package com.yourname.mall.module.ai.dto;

import jakarta.validation.constraints.*;

/** version 用于防止两个管理页面无意覆盖发布选择。 */
public record RagSettings(@NotNull Boolean enabled, @Positive Long baseId, @Positive Long indexId,
                          @NotNull @Min(1) @Max(5) Integer topK,
                          @NotNull @DecimalMin("0") @DecimalMax("1") Double minScore,
                          @NotNull @Min(1) @Max(99) Integer keywordWeight,
                          @NotNull @PositiveOrZero Long version) {}
