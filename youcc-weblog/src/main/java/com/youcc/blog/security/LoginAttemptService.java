package com.youcc.blog.security;

import com.youcc.blog.common.RedisScriptUtils;
import com.youcc.blog.common.constant.AuthConstants;
import com.youcc.blog.common.constant.RedisKeyConstants;
import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.exception.BizException;
import com.youcc.blog.exception.RateLimitException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 登录限流与失败锁定（基于 Redis）。
 * <ul>
 *   <li>单 IP 每分钟最多 5 次登录尝试，超限抛 42901；</li>
 *   <li>连续失败 10 次锁定 15 分钟，锁定期间直接返回 42901；</li>
 *   <li>登录成功后清除该 IP 的连续失败计数。</li>
 * </ul>
 * 说明：失败计数「连续」的判定依赖 15 分钟过期时间——15 分钟内没有新的失败则自动清零。
 */
@Slf4j
@Component
public class LoginAttemptService {

    /** 记录一次登录失败：计数 + 首次设置过期 + 达阈值写锁定并清零（原子执行） */
    private static final DefaultRedisScript<Long> RECORD_FAILURE_SCRIPT =
            RedisScriptUtils.load("lua/login_fail_record.lua", Long.class);

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private RateLimiter rateLimiter;

    /**
     * 登录前检查：处于锁定状态或超过频率限制时直接抛出 42901。
     */
    public void checkAllowed(String clientIp) {
        try {
            // 1. 锁定检查：连续失败达阈值后写入的锁定标记仍在有效期内
            String lockKey = RedisKeyConstants.buildKey(RedisKeyConstants.AUTH_LOGIN_LOCK_PREFIX, clientIp);
            Long lockTtl = stringRedisTemplate.getExpire(lockKey, TimeUnit.SECONDS);
            if (lockTtl != null && lockTtl > 0) {
                throw new RateLimitException(lockTtl);
            }
            // 2. 频率检查：一分钟窗口内超过 5 次
            String rateKey = RedisKeyConstants.buildKey(RedisKeyConstants.AUTH_LOGIN_RATE_PREFIX, clientIp);
            rateLimiter.acquire(rateKey, AuthConstants.LOGIN_MAX_ATTEMPTS_PER_MINUTE, AuthConstants.LOGIN_RATE_WINDOW);
        } catch (DataAccessException e) {
            // Redis 不可用不能当成「放行」或「锁定」，统一按认证服务不可用返回 50303
            log.warn("登录限流存储不可用 ip={}", clientIp, e);
            throw new BizException(ErrorCode.AUTH_UNAVAILABLE);
        }
    }

    /**
     * 记录一次登录失败；连续失败达到阈值时写入锁定标记并清零失败计数。
     * <p>
     * 计数、设置过期、写锁定标记、清零失败计数由 Lua 脚本在 Redis 内原子完成，
     * 不会出现「计数已加但未设 TTL」或「锁已写但计数未清」的中间状态。
     */
    public void recordFailure(String clientIp) {
        try {
            String failKey = RedisKeyConstants.buildKey(RedisKeyConstants.AUTH_LOGIN_FAIL_PREFIX, clientIp);
            String lockKey = RedisKeyConstants.buildKey(RedisKeyConstants.AUTH_LOGIN_LOCK_PREFIX, clientIp);
            // 原子执行：计数 +1，首次设置过期，达到阈值则写锁定并删除失败计数
            Long failures = stringRedisTemplate.execute(
                    RECORD_FAILURE_SCRIPT,
                    List.of(failKey, lockKey),
                    String.valueOf(AuthConstants.LOGIN_LOCK_DURATION.toSeconds()),
                    String.valueOf(AuthConstants.LOGIN_MAX_FAILURES));
            if (failures != null && failures >= AuthConstants.LOGIN_MAX_FAILURES) {
                log.warn("连续登录失败 {} 次，已锁定 ip={} 时长={} 分钟",
                        failures, clientIp, AuthConstants.LOGIN_LOCK_DURATION.toMinutes());
            }
        } catch (DataAccessException e) {
            // 计数失败不能覆盖原本的「用户名或密码错误」响应，记录日志即可
            log.warn("登录失败计数存储不可用 ip={}", clientIp, e);
        }
    }

    /**
     * 登录成功：清除该 IP 的连续失败计数。
     */
    public void recordSuccess(String clientIp) {
        try {
            // 登录成功即断开「连续失败」，删除失败计数
            String failKey = RedisKeyConstants.buildKey(RedisKeyConstants.AUTH_LOGIN_FAIL_PREFIX, clientIp);
            stringRedisTemplate.delete(failKey);
        } catch (DataAccessException e) {
            // 清理失败计数失败不影响本次登录结果，记录日志即可
            log.warn("清除登录失败计数失败 ip={}", clientIp, e);
        }
    }
}
