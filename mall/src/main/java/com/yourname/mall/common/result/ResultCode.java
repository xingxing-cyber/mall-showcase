package com.yourname.mall.common.result;

/**
 * 业务状态码。
 *
 * 约定：
 * - 0        成功
 * - 1xxx     通用错误
 * - 2xxx     用户/认证
 * - 3xxx     商品
 * - 4xxx     购物车
 * - 5xxx     订单
 * - 6xxx     支付
 * - 7xxx     AI
 */
public final class ResultCode {

    private ResultCode() {
    }

    public static final int SUCCESS = 0;

    // ---------- 通用 ----------
    public static final int FAIL = 1000;
    public static final int PARAM_ERROR = 1001;
    public static final int UNAUTHORIZED = 1002;
    public static final int FORBIDDEN = 1003;
    public static final int NOT_FOUND = 1004;
    public static final int SYSTEM_ERROR = 1005;
    public static final int REPEAT_SUBMIT = 1006;
    public static final int RATE_LIMIT = 1007;

    // ---------- 用户 ----------
    public static final int USER_NOT_FOUND = 2001;
    public static final int USERNAME_EXISTS = 2002;
    public static final int PASSWORD_ERROR = 2003;
    public static final int USER_DISABLED = 2004;
    public static final int TOKEN_INVALID = 2005;
    public static final int ADDRESS_NOT_FOUND = 2006;

    // ---------- 商品 ----------
    public static final int PRODUCT_NOT_FOUND = 3001;
    public static final int PRODUCT_OFF_SHELF = 3002;
    public static final int SKU_NOT_FOUND = 3003;
    public static final int CATEGORY_NOT_FOUND = 3004;

    // ---------- 购物车 ----------
    public static final int CART_EMPTY = 4001;
    public static final int CART_ITEM_NOT_FOUND = 4002;

    // ---------- 订单 ----------
    public static final int ORDER_NOT_FOUND = 5001;
    public static final int STOCK_NOT_ENOUGH = 5002;
    public static final int ORDER_STATUS_ILLEGAL = 5003;
    public static final int ORDER_ALREADY_PAID = 5004;

    // ---------- 支付 ----------
    public static final int PAY_FAILED = 6001;
    public static final int PAY_CALLBACK_INVALID = 6002;

    // ---------- AI ----------
    public static final int AI_DISABLED = 7001;
    public static final int AI_RATE_LIMIT = 7002;
    public static final int AI_MESSAGE_TOO_LONG = 7003;
    public static final int AI_DAILY_LIMIT = 7004;
    public static final int AI_BUSY = 7005;
    public static final int AI_GUARD_UNAVAILABLE = 7006;
}
