package com.yourname.mall.module.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data
@TableName("knowledge_base")
public class KnowledgeBase {
    @TableId(type=IdType.AUTO)
    private Long id;
    private String name;
    private String description;
    private Integer enabled;
}
