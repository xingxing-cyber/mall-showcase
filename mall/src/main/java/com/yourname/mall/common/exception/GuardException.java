package com.yourname.mall.common.exception;

import com.yourname.mall.common.result.ResultCode;

/** 可直接展示的保护提示；不包含用户标识、密钥或依赖异常。 */
public final class GuardException extends RuntimeException {
    public final int code;
    public final long retryAfter;

    public GuardException(int code,String message,long retryAfter) {
        super(message,null,false,false);
        this.code=code;
        this.retryAfter=Math.max(1,retryAfter);
    }

    public static GuardException unavailable() {
        return new GuardException(ResultCode.AI_GUARD_UNAVAILABLE,"暂时无法核对 AI 额度，请稍后再试。仍可查询我的订单。",5);
    }
}
