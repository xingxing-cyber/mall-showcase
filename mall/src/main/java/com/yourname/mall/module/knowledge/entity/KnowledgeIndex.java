package com.yourname.mall.module.knowledge.entity;

public record KnowledgeIndex(long id, long baseId, long profileId, String endpoint, String model,
                             String status, int total, int completed, int dimensions, String errorMessage) {
    public boolean busy() { return "QUEUED".equals(status) || "RUNNING".equals(status); }
}
