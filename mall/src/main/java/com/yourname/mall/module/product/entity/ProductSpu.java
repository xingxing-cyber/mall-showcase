package com.yourname.mall.module.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@TableName(value = "product_spu", autoResultMap = true)
public class ProductSpu {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long categoryId;

    private String name;

    private String subtitle;

    private String mainImage;

    /** JSON 数组，靠 autoResultMap + JacksonTypeHandler 自动映射 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> images;

    private String detail;

    /** 展示价，取最低 SKU 价（冗余字段，方便列表排序） */
    private BigDecimal price;

    private Integer sales;

    @JsonIgnore
    private Long contentVersion;

    /** 0下架 1上架 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
