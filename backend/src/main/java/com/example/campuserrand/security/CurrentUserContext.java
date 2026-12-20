package com.example.campuserrand.security;

import com.example.campuserrand.common.BusinessException;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * 当前登录用户上下文。
 *
 * JwtAuthFilter 会把 token 解析出的用户 id 放到当前请求属性中。
 * 服务层需要强制使用“当前登录用户”时，可以从这里读取，避免信任请求体中的 operatorId/fromUserId。
 */
public final class CurrentUserContext {
    public static final String ATTR_USER_ID = "CURRENT_USER_ID";

    private CurrentUserContext() {
    }

    public static Long getCurrentUserId() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return null;
        }
        Object value = attrs.getAttribute(ATTR_USER_ID, RequestAttributes.SCOPE_REQUEST);
        return value instanceof Long ? (Long) value : null;
    }

    /**
     * 获取当前用户 id；如果没有登录信息，直接抛出业务异常。
     */
    public static Long requireCurrentUserId() {
        Long userId = getCurrentUserId();
        if (userId == null || userId <= 0) {
            throw new BusinessException("未登录或登录已过期，请重新登录");
        }
        return userId;
    }
}
