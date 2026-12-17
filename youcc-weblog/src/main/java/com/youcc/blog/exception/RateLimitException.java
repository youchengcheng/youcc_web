package com.youcc.blog.exception;

import com.youcc.blog.enums.ErrorCode;
import lombok.Getter;

/**
 * 限流异常。超过频率限制或处于锁定状态时抛出，由 {@link GlobalExceptionHandler} 转为
 * HTTP 429 + 业务码 42901，并在响应头附带 {@code Retry-After}（秒）。
 */
@Getter
public class RateLimitException extends BizException {

    /** 建议客户端等待的秒数，写入 Retry-After 响应头 */
    private final long retryAfterSeconds;

    public RateLimitException(long retryAfterSeconds) {
        super(ErrorCode.TOO_MANY_REQUESTS);
        this.retryAfterSeconds = retryAfterSeconds;
    }
}
