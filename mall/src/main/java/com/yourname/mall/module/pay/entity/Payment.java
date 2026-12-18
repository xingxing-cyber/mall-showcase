package com.yourname.mall.module.pay.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("payment")
public class Payment {

    /** 待支付 */
    public static final int STATUS_PENDING = 0;
    /** 支付成功 */
    public static final int STATUS_SUCCESS = 1;
    /** 支付失败 */
    public static final int STATUS_FAILED = 2;

    public static final int STATUS_REFUNDED = 3;

    /** 模拟支付 */
    public static final int TYPE_MOCK = 1;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private String orderNo;

    /** ★ 支付流水号，uk_pay_no 唯一索引保证重复回调只处理一次 */
    private String payNo;

    private BigDecimal amount;

    private Integer payType;

    private Integer status;

    private LocalDateTime callbackTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
