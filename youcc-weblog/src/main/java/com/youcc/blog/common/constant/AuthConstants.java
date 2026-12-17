package com.youcc.blog.common.constant;

/**
 * 认证相关常量。
 */
public final class AuthConstants {

    /** 请求属性：认证存储（Redis）不可用 */
    public static final String ATTR_AUTH_UNAVAILABLE = "AUTH_STORE_UNAVAILABLE";

    /** 令牌所在请求头 */
    public static final String HEADER = "Authorization";

    /** Bearer 前缀（含一个空格） */
    public static final String BEARER_PREFIX = "Bearer ";

    private AuthConstants() {
    }
}
