package com.yourname.mall.module.agent.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** 模型引用来自后台候选列表，不接受密钥、服务地址或自定义工具定义。 */
public record AgentConfig(
        @NotBlank @Size(max=40) String name,
        @NotBlank @Pattern(regexp="shop|support|gift|chart") String avatar,
        @NotNull @Size(max=200) String description,
        @NotBlank @Size(max=4000) String prompt,
        @Size(max=90) String modelRef, @Positive Long indexId,
        @NotNull @Size(max=8) List<@NotBlank @Size(max=40) String> tools,
        @NotNull @Min(1) @Max(12) Integer maxSteps,
        @NotNull @Min(1) @Max(32768) Integer maxTokens,
        @NotNull @Min(1) @Max(60) Integer timeoutSeconds) {

    public record Edit(@Positive long revision, @Valid @NotNull AgentConfig config) {}
    public record Change(@Positive long revision) {}
    public record Switch(@Positive long revision, @NotNull Boolean enabled) {}
    public record Preview(@Valid @NotNull AgentConfig config, @Size(max=80) String keyword, @Valid ToolCall call) {}
    public record Debug(@Positive int version, @Size(max=80) String keyword, @Valid ToolCall call) {}
}
