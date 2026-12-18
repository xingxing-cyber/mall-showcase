package com.yourname.mall.module.pay.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import lombok.Data;

/** 发起支付请求 */
@Data
public class PayRequestDTO {

    @NotBlank(message = "订单号不能为空")
    private String orderNo;

    /** 支付方式，目前只有 1 = 模拟支付 */
    @Min(value=1,message="目前仅支持模拟支付")
    @Max(value=1,message="目前仅支持模拟支付")
    private Integer payType = 1;
}
