package com.yourname.mall.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存占用流水。
 *
 * 解决两个问题：
 * 1. 超时/取消时要知道"这单扣了多少库存"，才能精确还回去
 * 2. 重复取消不能重复加库存 —— 靠 status 保证只释放一次
 *
 * uk_order_sku 唯一索引保证一个订单的一个 SKU 只有一条占用记录。
 */
@Data
@TableName("stock_record")
public class StockRecord {

    /** 占用中 */
    public static final int STATUS_OCCUPIED = 0;
    /** 已消耗（支付成功，只有退款入库后才可释放） */
    public static final int STATUS_CONSUMED = 1;
    /** 已释放（退回库存） */
    public static final int STATUS_RELEASED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long skuId;

    private String orderNo;

    private Integer quantity;

    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
