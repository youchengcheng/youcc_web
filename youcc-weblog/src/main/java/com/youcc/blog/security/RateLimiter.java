package com.youcc.blog.security;

import com.youcc.blog.common.RedisScriptUtils;
import com.youcc.blog.exception.RateLimitException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 基于 Redis 的固定窗口限流工具。
 * <p>
 * 用 Lua 脚本原子执行「{@code INCR} + 首次 {@code EXPIRE}」：脚本在 Redis 内一次性执行，
 * 避免计数成功后、设置过期前发生异常导致键永久无 TTL。窗口内计数超过上限即抛出
 * {@link RateLimitException}（42901），并带上窗口剩余秒数作为 {@code Retry-After}。
 * 单实例部署无需考虑多节点同步；键全部带 TTL 自动清理。
 */
@Slf4j
@Component
public class RateLimiter {

    /** 计数 + 首次设置过期时间（原子执行） */
    private static final DefaultRedisScript<Long> ACQUIRE_SCRIPT =
            RedisScriptUtils.load("lua/rate_limit_acquire.lua", Long.class);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 对指定键做一次计数并校验是否超限。
     *
     * @param key    限流键（完整 Redis 键）
     * @param limit  窗口内允许的最大次数
     * @param window 窗口时长
     * @throws RateLimitException 超过上限时抛出，携带 Retry-After 秒数
     */
    public void acquire(String key, int limit, Duration window) {
        // Lua 脚本原子完成 INCR 与首次 EXPIRE，返回本次计数
        Long count = stringRedisTemplate.execute(
                ACQUIRE_SCRIPT, List.of(key), String.valueOf(window.toSeconds()));
        if (count == null) {
            return;
        }
        // 超过上限：取窗口剩余秒数作为 Retry-After
        if (count > limit) {
            Long ttl = stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
            long retryAfter = (ttl != null && ttl > 0) ? ttl : window.toSeconds();
            log.warn("触发限流 key={} count={} limit={} retryAfter={}s", key, count, limit, retryAfter);
            throw new RateLimitException(retryAfter);
        }
    }
}
