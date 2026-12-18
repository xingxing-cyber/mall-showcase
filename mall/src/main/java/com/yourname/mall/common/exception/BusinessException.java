package com.yourname.mall.common.exception;

import com.yourname.mall.common.result.ResultCode;
import lombok.Getter;

/**
 * 业务异常。所有可预期的业务错误都抛这个，别抛 RuntimeException。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        this(ResultCode.FAIL, message);
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public static BusinessException of(String message) {
        return new BusinessException(message);
    }

    public static BusinessException of(int code, String message) {
        return new BusinessException(code, message);
    }
}
