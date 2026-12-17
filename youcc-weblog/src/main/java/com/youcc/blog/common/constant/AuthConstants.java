package com.youcc.blog.common.constant;

import java.time.Duration;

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

    /** 初始化时创建的管理员固定用户名 */
    public static final String ADMIN_USERNAME = "admin";

    /** 单个 IP 每分钟最多登录尝试次数 */
    public static final int LOGIN_MAX_ATTEMPTS_PER_MINUTE = 5;

    /** 登录频率限制窗口时长 */
    public static final Duration LOGIN_RATE_WINDOW = Duration.ofMinutes(1);

    /** 连续登录失败达到该次数后锁定 */
    public static final int LOGIN_MAX_FAILURES = 10;

    /** 登录锁定时长，同时作为失败计数的静默过期时间 */
    public static final Duration LOGIN_LOCK_DURATION = Duration.ofMinutes(15);

    private AuthConstants() {
    }
}
