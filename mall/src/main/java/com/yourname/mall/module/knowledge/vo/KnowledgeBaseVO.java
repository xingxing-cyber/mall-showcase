package com.yourname.mall.module.knowledge.vo;

public record KnowledgeBaseVO(long id, String name, String description, int enabled,
                              long documentCount, long chunkCount, long pending) {}
