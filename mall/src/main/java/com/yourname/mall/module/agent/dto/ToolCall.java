package com.yourname.mall.module.agent.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.*;

public record ToolCall(@NotBlank @Size(max=48) String tool, @NotNull JsonNode arguments) {}
