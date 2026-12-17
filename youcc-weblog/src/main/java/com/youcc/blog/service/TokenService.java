package com.youcc.blog.service;

import java.time.Instant;

/**
 * 登录令牌服务接口。令牌为不透明随机串，服务端副本存于 Redis，采用滑动过期。
 */
public interface TokenService {

    /**
     * 签发令牌。
     *
     * @param userId 用户 ID
     * @return 令牌值与过期时间
     */
    IssuedToken issue(Long userId);

    /**
     * 校验令牌并返回用户 ID；无效返回 null。
     * 校验通过时按策略执行滑动续期。
     */
    Long resolve(String token);

    /**
     * 吊销单个令牌（登出）。
     */
    void revoke(String token);

    /**
     * 吊销某用户的全部令牌（修改密码后强制所有设备重新登录）。
     */
    void revokeAll(Long userId);

    /**
     * 签发结果。
     *
     * @param value     令牌值
     * @param expiresAt 过期时间
     */
    record IssuedToken(String value, Instant expiresAt) {
    }
}
