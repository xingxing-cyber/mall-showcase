package com.yourname.mall.module.pay.vo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PayVO {

    private String orderNo;

    private String payNo;

    private BigDecimal amount;

    /** 模拟支付所需的签名，前端回调时原样带回 */
    private String sign;

    private String payUrl;

    /** 支付状态 */
    private Integer status;

    private String statusDesc;
}
