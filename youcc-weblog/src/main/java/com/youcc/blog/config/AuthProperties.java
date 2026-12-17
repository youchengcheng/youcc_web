package com.youcc.blog.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 登录令牌配置，对应 {@code blog.auth.*}。
 * <p>
 * 令牌存于 Redis，采用滑动过期：剩余有效期低于阈值时自动续到完整有效期，
 * 用户只要在有效期内访问过一次，就不会在使用过程中失效。
 */
@Data
@ConfigurationProperties(prefix = "blog.auth")
public class AuthProperties {

    /** 令牌有效期（天） */
    private int expireDays = 7;

    /** 剩余有效期低于该值（天）时自动续期 */
    private int renewThresholdDays = 3;
}
