package com.yourname.mall.module.knowledge.entity;

import com.yourname.mall.module.knowledge.enums.DocumentStatus;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("knowledge_document")
public class KnowledgeDocument {
    @TableId(type=IdType.AUTO)
    private Long id;
    private Long baseId;
    private String filename;
    private Integer fileSize;
    @JsonIgnore
    @TableField(select=false)
    private byte[] source;
    private Integer enabled;
    private DocumentStatus status;
    private Integer attempt;
    private LocalDateTime started;
    private String errorMessage;
    private Integer charCount;
    private Integer chunkCount;
    private LocalDateTime created;
}
