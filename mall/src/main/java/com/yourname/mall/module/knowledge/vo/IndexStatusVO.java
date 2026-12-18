package com.yourname.mall.module.knowledge.vo;

public record IndexStatusVO(Long indexId, Long profileId, String model, String endpoint, String status, String errorMessage,
                            int total, int completed, int dimensions, int eligible, int indexed,
                            String snapshot, boolean compatible) {}

