package com.youcc.blog.security;

import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.exception.BizException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 登录用户工具类。
 * <p>
 * {@link TokenAuthenticationFilter} 校验令牌通过后，会把用户 ID（{@code Long}）作为 principal
 * 放入 SecurityContext，本类负责从中取出当前登录用户 ID。
 * <p>
 * 注意：仅在已认证的请求线程内有效；公开接口与登录接口取不到用户（返回 null）。
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /**
     * 获取当前登录用户 ID；未登录或匿名访问返回 null。
     */
    public static Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // 未认证，或 Spring Security 为公开接口注入的匿名用户（principal 是 "anonymousUser"）
        if (authentication == null || !authentication.isAuthenticated() || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        // 过滤器放入的 principal 就是 Long 类型的 userId
        return authentication.getPrincipal() instanceof Long userId ? userId : null;
    }

    /**
     * 获取当前登录用户 ID；未登录抛出 40101 业务异常。
     */
    public static Long getRequiredUserId() {
        Long userId = getCurrentUserId();
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return userId;
    }

    /**
     * 当前请求是否已登录。
     */
    public static boolean isAuthenticated() {
        return getCurrentUserId() != null;
    }
}
