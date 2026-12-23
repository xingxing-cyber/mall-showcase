package com.yourname.mall.module.flash.vo;

import java.math.BigDecimal;

/** 所有时间均为 Unix 毫秒；state 和 orderNo 只关联当前买家本人。 */
public record FlashCard(long id,long skuId,long spuId,String name,String skuName,String image,
                        BigDecimal listPrice,BigDecimal price,int quota,int remaining,
                        long startsAt,long endsAt,int stopped,int available,
                        String state,String orderNo,String failure,Integer queued,Integer failed) {}
