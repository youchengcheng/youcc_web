package com.youcc.blog.common.constant;

/**
 * Redis 键前缀常量。集中管理所有 Redis 键的命名，避免前缀字符串散落在各个 Service 中。
 * <p>
 * 格式约定：{@code blog:{业务}:{类型}:}，完整键由前缀 + 后缀拼成，
 * 例如 {@code RedisKeyConstants.buildKey(RedisKeyConstants.AUTH_TOKEN_PREFIX, "K7xP...")}
 * → {@code blog:auth:token:K7xP...}。
 */
public final class RedisKeyConstants {

    /** 登录令牌 → 用户 ID */
    public static final String AUTH_TOKEN_PREFIX = "blog:auth:token:";

    /** 用户 → 其全部登录令牌集合 */
    public static final String AUTH_USER_TOKENS_PREFIX = "blog:auth:user:";

    /** 登录接口频率限制：按 IP 计数，5 次/分钟 */
    public static final String AUTH_LOGIN_RATE_PREFIX = "blog:rl:login:";

    /** 登录连续失败计数：按 IP 计数，达到阈值后锁定 */
    public static final String AUTH_LOGIN_FAIL_PREFIX = "blog:rl:login:fail:";

    /** 登录失败锁定标记：按 IP 写入，有效期即锁定时长 */
    public static final String AUTH_LOGIN_LOCK_PREFIX = "blog:rl:login:lock:";

    private RedisKeyConstants() {
    }

    /**
     * 用前缀拼接完整 Redis 键。
     *
     * @param prefix 键前缀
     * @param suffix 键的后缀（令牌值、用户 ID 等）
     * @return 完整 Redis 键
     */
    public static String buildKey(String prefix, Object suffix) {
        return prefix + suffix;
    }
}
