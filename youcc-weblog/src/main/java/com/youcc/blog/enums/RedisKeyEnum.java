package com.youcc.blog.enums;

import lombok.Getter;

/**
 * Redis 键前缀枚举。集中管理所有 Redis 键的命名，避免前缀字符串散落在各个 Service 中。
 * <p>
 * 格式约定：{@code blog:{业务}:{类型}:}，完整键由前缀 + 后缀拼成，
 * 例如 {@code RedisKeyEnum.AUTH_TOKEN.buildKey("K7xP...")} → {@code blog:auth:token:K7xP...}。
 */
@Getter
public enum RedisKeyEnum {

    /** 登录令牌 → 用户 ID */
    AUTH_TOKEN("blog:auth:token:"),

    /** 用户 → 其全部登录令牌集合 */
    AUTH_USER_TOKENS("blog:auth:user:");

    /** 键前缀 */
    private final String prefix;

    RedisKeyEnum(String prefix) {
        this.prefix = prefix;
    }

    /**
     * 用前缀拼接完整 Redis 键。
     *
     * @param suffix 键的后缀（令牌值、用户 ID 等）
     * @return 完整 Redis 键
     */
    public String buildKey(Object suffix) {
        return prefix + suffix;
    }
}
