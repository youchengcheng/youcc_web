package com.youcc.blog.exception;

import com.youcc.blog.enums.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 业务异常。业务代码中主动抛出，由 {@link GlobalExceptionHandler} 统一转换为响应体。
 * <p>
 * 用法示例：
 * <pre>
 * throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
 * </pre>
 */
@Getter
public class BizException extends RuntimeException {

    /** 业务错误码 */
    private final int code;

    /** HTTP 状态码 */
    private final HttpStatus httpStatus;

    /** 附加载荷，可空（如校验失败的字段明细） */
    private final Object data;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
        this.httpStatus = errorCode.getHttpStatus();
        this.data = null;
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
        this.httpStatus = errorCode.getHttpStatus();
        this.data = null;
    }

    public BizException(ErrorCode errorCode, String message, Object data) {
        super(message);
        this.code = errorCode.getCode();
        this.httpStatus = errorCode.getHttpStatus();
        this.data = data;
    }

    public BizException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.code = errorCode.getCode();
        this.httpStatus = errorCode.getHttpStatus();
        this.data = null;
    }

    /**
     * 业务异常不需要堆栈（属于可预期分支），去掉堆栈填充以降低开销。
     * 保留 cause 以便排查下层异常。
     */
    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }
}
