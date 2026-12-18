package com.yourname.mall.module.knowledge.dto;

import jakarta.validation.constraints.NotNull;

public record DocumentToggleDTO(@NotNull(message="请选择文档状态") Boolean enabled) {}
