package com.yourname.mall.module.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@TableName(value = "product_sku", autoResultMap = true)
public class ProductSku {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long spuId;

    private String skuName;

    /** 规格属性，如 {"颜色":"红","尺码":"L"} */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, String> attrs;

    /** ★ 价格在 SKU 上 */
    private BigDecimal price;

    /** ★ 库存在 SKU 上 */
    private Integer stock;

    private String image;

    public String displayImage(ProductSpu product) {
        return image == null || image.isBlank() ? product.getMainImage() : image;
    }

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
