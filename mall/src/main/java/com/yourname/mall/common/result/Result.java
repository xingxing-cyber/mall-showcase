package com.yourname.mall.common.result;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;

/**
 * 统一返回结构：{ code, msg, data }
 * code = 0 表示成功。
 */
@Data
public class Result<T> implements Serializable {

    private int code;
    private String msg;
    private T data;

    public static <T> Result<T> success() {
        return success(null);
    }

    public static <T> Result<T> success(T data) {
        Result<T> r = new Result<>();
        r.code = ResultCode.SUCCESS;
        r.msg = "ok";
        r.data = data;
        return r;
    }

    public static <T> Result<T> fail(String msg) {
        return fail(ResultCode.FAIL, msg);
    }

    public static <T> Result<T> fail(int code, String msg) {
        Result<T> r = new Result<>();
        r.code = code;
        r.msg = msg;
        return r;
    }

    /** 仅供服务端判断，不序列化到响应里（否则前端会多收一个 success 字段） */
    @JsonIgnore
    public boolean isSuccess() {
        return this.code == ResultCode.SUCCESS;
    }
}
