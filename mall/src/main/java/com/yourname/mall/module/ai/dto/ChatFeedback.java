package com.yourname.mall.module.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChatFeedback(@NotBlank @Pattern(regexp="有帮助|答非所问|信息不准确|不够详细|其他原因") String rating) {}
