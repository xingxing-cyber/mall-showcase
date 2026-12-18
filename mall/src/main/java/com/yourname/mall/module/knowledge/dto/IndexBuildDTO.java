package com.yourname.mall.module.knowledge.dto;

import jakarta.validation.constraints.*;

public record IndexBuildDTO(@NotNull @Positive Long profileId, @NotBlank @Size(max=512) String endpoint,
                            @NotBlank @Size(max=128) String model, @NotBlank @Size(max=36) String snapshot) {}
