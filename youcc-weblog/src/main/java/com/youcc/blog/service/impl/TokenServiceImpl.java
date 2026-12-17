package com.youcc.blog.service.impl;

import com.youcc.blog.config.AuthProperties;
import com.youcc.blog.common.constant.RedisKeyConstants;
import com.youcc.blog.service.TokenService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 登录令牌服务实现。令牌为不透明随机串，服务端副本存于 Redis：
 * <ul>
 *   <li>{@code blog:auth:token:{token}} → userId，TTL 为有效期；</li>
 *   <li>{@code blog:auth:user:{userId}} → 该用户全部 token 的集合，用于改密码/强制下线时批量吊销。</li>
 * </ul>
 * 滑动过期：每次校验通过后，若剩余有效期低于阈值，自动续到完整有效期。
 * <p>
 * 本类不捕获 Redis 异常：由调用方（过滤器）识别为「认证服务不可用」。
 */
@Slf4j
@Service
public class TokenServiceImpl implements TokenService {

    /** 密码学安全随机数，用于生成不可预测的令牌 */
    private static final SecureRandom RANDOM = new SecureRandom();

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private AuthProperties authProperties;

    @Override
    public IssuedToken issue(Long userId) {
        // 生成 32 字节随机令牌
        String token = randomToken();
        // 有效期取配置（默认 7 天）
        Duration ttl = Duration.ofDays(authProperties.getExpireDays());

        // 令牌 → userId，带 TTL，到期由 Redis 自动删除
        stringRedisTemplate.opsForValue().set(tokenKey(token), String.valueOf(userId), ttl);
        // 同时记录到「用户 → 令牌集合」，便于按用户批量吊销；集合同样设 TTL
        String userKey = userTokensKey(userId);
        stringRedisTemplate.opsForSet().add(userKey, token);
        stringRedisTemplate.expire(userKey, ttl);

        // 截断到秒，避免响应与日志出现纳秒精度（如 2026-12-24T06:27:35Z）
        Instant expiresAt = Instant.now().plus(ttl).truncatedTo(ChronoUnit.SECONDS);
        log.debug("已签发登录令牌 userId={} expiresAt={}", userId, expiresAt);
        return new IssuedToken(token, expiresAt);
    }

    @Override
    public Long resolve(String token) {
        // 空令牌直接视为无效
        if (token == null || token.isBlank()) {
            return null;
        }
        String key = tokenKey(token);
        // 查 Redis：键不存在（已过期/已吊销）返回 null
        String value = stringRedisTemplate.opsForValue().get(key);
        if (value == null) {
            return null;
        }
        Long userId;
        try {
            userId = Long.valueOf(value);
        } catch (NumberFormatException e) {
            // 数据异常（非数字）：删除脏键并按无效处理
            log.warn("令牌数据异常，已删除: {}", key);
            stringRedisTemplate.delete(key);
            return null;
        }
        // 校验通过后尝试滑动续期
        renewIfNeeded(key, userId);
        return userId;
    }

    @Override
    public void revoke(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        String key = tokenKey(token);
        // 先查 userId，以便同步清理用户令牌集合中的记录
        String value = stringRedisTemplate.opsForValue().get(key);
        if (value != null) {
            // 删除令牌本身 → 立即失效
            stringRedisTemplate.delete(key);
            // 从用户令牌集合中移除
            stringRedisTemplate.opsForSet().remove(userTokensKey(Long.valueOf(value)), token);
            log.info("已吊销登录令牌 userId={}", value);
        }
    }

    @Override
    public void revokeAll(Long userId) {
        if (userId == null) {
            return;
        }
        String userKey = userTokensKey(userId);
        // 取出该用户名下全部令牌
        Set<String> tokens = stringRedisTemplate.opsForSet().members(userKey);
        if (tokens != null && !tokens.isEmpty()) {
            // 逐个删除令牌键
            tokens.forEach(token -> stringRedisTemplate.delete(tokenKey(token)));
            log.info("已吊销用户全部登录令牌 userId={} count={}", userId, tokens.size());
        }
        // 删除用户令牌集合本身
        stringRedisTemplate.delete(userKey);
    }

    /**
     * 滑动续期：剩余有效期低于阈值时，把令牌与用户令牌集合都续到完整有效期。
     */
    private void renewIfNeeded(String tokenKey, Long userId) {
        // 查询令牌剩余秒数
        Long remainingSeconds = stringRedisTemplate.getExpire(tokenKey, TimeUnit.SECONDS);
        if (remainingSeconds == null || remainingSeconds < 0) {
            // -1 无 TTL、-2 键不存在：交给 TTL 兜底，不做处理
            return;
        }
        long threshold = Duration.ofDays(authProperties.getRenewThresholdDays()).toSeconds();
        // 仅当剩余时间不足阈值时才续期，减少无意义的写操作
        if (remainingSeconds < threshold) {
            Duration full = Duration.ofDays(authProperties.getExpireDays());
            // 令牌键与用户令牌集合同时续到完整有效期
            stringRedisTemplate.expire(tokenKey, full);
            stringRedisTemplate.expire(userTokensKey(userId), full);
            log.debug("登录令牌已续期 userId={} 剩余={}s", userId, remainingSeconds);
        }
    }

    /**
     * 生成 32 字节随机令牌（Base64URL，无填充，43 字符）。
     */
    private String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        // Base64URL 编码：不含 + / =，可直接放进 URL 与请求头
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String tokenKey(String token) {
        return RedisKeyConstants.buildKey(RedisKeyConstants.AUTH_TOKEN_PREFIX, token);
    }

    private String userTokensKey(Long userId) {
        return RedisKeyConstants.buildKey(RedisKeyConstants.AUTH_USER_TOKENS_PREFIX, userId);
    }
}
