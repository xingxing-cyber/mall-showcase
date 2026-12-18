package com.yourname.mall.module.pay.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 支付回调请求（模拟第三方支付平台回调）。
 *
 * 真实场景下这些字段由支付平台发来，sign 用来验证请求没被伪造。
 */
@Data
public class PayCallbackDTO {

    @NotBlank(message = "支付流水号不能为空")
    private String payNo;

    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    @NotNull(message = "金额不能为空")
    private BigDecimal amount;

    /** 签名：防止伪造回调 */
    @NotBlank(message = "签名不能为空")
    private String sign;
}
