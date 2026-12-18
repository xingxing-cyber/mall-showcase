package com.yourname.mall.module.knowledge.entity;

/** (documentId, seq) 为复合主键，使用显式批量插入。 */
public record KnowledgeChunk(long documentId, int seq, String content) {}
