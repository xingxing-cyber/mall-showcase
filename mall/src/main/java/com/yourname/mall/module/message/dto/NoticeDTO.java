package com.yourname.mall.module.message.dto;

import jakarta.validation.constraints.*;

public record NoticeDTO(@NotBlank @Size(max=80) String title, @NotBlank @Size(max=1000) String body) {}
