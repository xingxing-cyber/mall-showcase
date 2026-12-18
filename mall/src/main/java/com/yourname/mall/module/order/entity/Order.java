package com.yourname.mall.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("orders")
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 雪花算法生成的订单号，对用户可见 */
    private String orderNo;

    private Long userId;

    private BigDecimal totalAmount;

    private BigDecimal freight;

    private BigDecimal payAmount;

    /** 见 OrderStatus */
    private Integer status;

    /** ★ 收货信息快照 JSON —— 存一份，不关联地址表 */
    private String receiverInfo;

    private String remark;

    private LocalDateTime expireTime;

    private LocalDateTime payTime;

    private LocalDateTime shipTime;

    private LocalDateTime receiveTime;

    private LocalDateTime closeTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
