package com.yourname.mall.module.order.vo;

import java.math.BigDecimal;
import java.util.Map;

/** 一次真实试算的商品快照。仅服务端生成，不能作为买家提交的加购参数。 */
public record SelectionItem(long skuId, String name, String skuName, int quantity,
                            BigDecimal unitPrice, BigDecimal subtotal, long spuId, int stock,
                            Map<String,String> attrs) {}
