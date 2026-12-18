package com.yourname.mall.module.ai.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@TableName("ai_settings")
public class ModelConfig {
    @TableId(type=IdType.AUTO)
    private Long id;
    private String label;
    private String kind;
    private boolean enabled;
    private String endpoint;
    private String model;
    private boolean managed;
    private BigDecimal temperature;
    private Integer maxTokens;
    private Integer timeoutSeconds;
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    private BigDecimal inputRate;
    @TableField(updateStrategy=FieldStrategy.ALWAYS)
    private BigDecimal outputRate;
    @JsonIgnore
    private String encryptedKey;
}
