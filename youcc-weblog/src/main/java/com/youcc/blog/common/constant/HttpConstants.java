package com.youcc.blog.common.constant;

/**
 * HTTP 请求头常量。集中管理代码中读取的请求头名称，避免字符串散落在各个工具类中。
 */
public final class HttpConstants {

    /** 代理转发链，格式为「客户端, 代理1, 代理2」，取第一个为真实客户端 IP */
    public static final String HEADER_X_FORWARDED_FOR = "X-Forwarded-For";

    /** Nginx 透传的真实客户端 IP */
    public static final String HEADER_X_REAL_IP = "X-Real-IP";

    private HttpConstants() {
    }
}
