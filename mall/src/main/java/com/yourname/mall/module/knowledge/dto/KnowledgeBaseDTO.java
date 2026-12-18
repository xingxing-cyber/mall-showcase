package com.yourname.mall.module.knowledge.dto;

import jakarta.validation.constraints.*;

public record KnowledgeBaseDTO(
        @NotBlank(message="请填写知识库名称") @Size(max=60,message="名称最多 60 字") String name,
        @Size(max=300,message="简介最多 300 字") String description,
        @NotNull(message="请选择知识库状态") Boolean enabled) {}
