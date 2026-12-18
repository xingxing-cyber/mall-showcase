package com.yourname.mall.module.review.dto;

import jakarta.validation.constraints.*;

public record ReviewReplyDTO(@NotBlank @Size(max=500) String reply) {}
