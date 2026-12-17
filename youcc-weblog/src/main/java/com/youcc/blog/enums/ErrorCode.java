package com.youcc.blog.enums;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 业务错误码。编码规则：HTTP 状态码 + 两位业务序号，例如 40401 = 404 下的第 01 号业务错误。
 * 与 docs/API.md 第 2 章的「错误码」表保持一致，新增错误码需同步更新文档。
 */
@Getter
public enum ErrorCode {

    /** 成功 */
    SUCCESS(200, HttpStatus.OK, "Success"),

    /** 参数校验失败，data 中会附带 fields 明细 */
    PARAM_INVALID(40001, HttpStatus.BAD_REQUEST, "参数校验失败"),

    /** 未登录、token 无效或已过期 */
    UNAUTHORIZED(40101, HttpStatus.UNAUTHORIZED, "未登录或登录状态已过期"),

    /** 已登录但无权限 */
    FORBIDDEN(40301, HttpStatus.FORBIDDEN, "没有操作权限"),

    /** 资源不存在 */
    NOT_FOUND(40401, HttpStatus.NOT_FOUND, "资源不存在"),

    /** 数据冲突，如 slug 重复、分类仍被文章引用 */
    CONFLICT(40901, HttpStatus.CONFLICT, "数据冲突"),

    /** 触发限流 */
    TOO_MANY_REQUESTS(42901, HttpStatus.TOO_MANY_REQUESTS, "请求过于频繁，请稍后再试"),

    /** 未预期的服务端错误 */
    INTERNAL_ERROR(50001, HttpStatus.INTERNAL_SERVER_ERROR, "服务器内部错误"),

    /** AI 功能未启用 */
    AI_DISABLED(50301, HttpStatus.SERVICE_UNAVAILABLE, "AI 功能未启用"),

    /** 搜索引擎与降级通道均不可用 */
    SEARCH_UNAVAILABLE(50302, HttpStatus.SERVICE_UNAVAILABLE, "搜索服务暂不可用"),

    /** 认证存储（Redis）不可用 */
    AUTH_UNAVAILABLE(50303, HttpStatus.SERVICE_UNAVAILABLE, "认证服务暂不可用，请稍后重试");

    /** 业务错误码 */
    private final int code;

    /** 对应的 HTTP 状态码 */
    private final HttpStatus httpStatus;

    /** 默认错误提示，可被具体异常覆盖 */
    private final String message;

    ErrorCode(int code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
