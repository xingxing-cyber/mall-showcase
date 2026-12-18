package com.yourname.mall.module.knowledge.vo;

import com.yourname.mall.module.knowledge.enums.DocumentStatus;

import java.time.LocalDateTime;

public record DocumentVO(long id, String filename, int fileSize, int enabled, DocumentStatus status,
                         String errorMessage, int charCount, int chunkCount, LocalDateTime created) {}
