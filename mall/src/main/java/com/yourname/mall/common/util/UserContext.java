package com.yourname.mall.common.util;

/**
 * 从当前请求的 SecurityContext 里取当前登录用户。
 *
 * 不要在 Controller 里手动解 token —— 统一从这里取，
 * 好处是换认证方式（比如以后上 SSO）只需要改一处。
 */
public final class UserContext {

    private static final ThreadLocal<Long> CURRENT_USER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(Long userId) {
        CURRENT_USER.set(userId);
    }

    public static Long getUserId() {
        return CURRENT_USER.get();
    }

    /** 取用户 id，取不到直接抛，避免 null 传递到业务层 */
    public static Long requireUserId() {
        Long id = CURRENT_USER.get();
        if (id == null) {
            throw new com.yourname.mall.common.exception.BusinessException(
                    com.yourname.mall.common.result.ResultCode.UNAUTHORIZED, "用户未登录");
        }
        return id;
    }

    /** ★ 必须清理，否则线程池复用会串号 */
    public static void clear() {
        CURRENT_USER.remove();
    }
}
