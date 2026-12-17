package com.youcc.blog.security;

import com.youcc.blog.common.constant.HttpConstants;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 客户端 IP 获取工具。
 * <p>
 * 生产环境经 Nginx 反向代理，{@code getRemoteAddr()} 拿到的是代理地址，
 * 因此优先读取 {@code X-Forwarded-For} / {@code X-Real-IP}。
 */
public final class ClientIpUtils {

    private ClientIpUtils() {
    }

    /**
     * 获取客户端 IP；多级代理时取 {@code X-Forwarded-For} 的第一个地址。
     */
    public static String getClientIp(HttpServletRequest httpServletRequest) {
        // 优先取代理转发链的第一个地址，即真实客户端 IP
        String forwardedFor = httpServletRequest.getHeader(HttpConstants.HEADER_X_FORWARDED_FOR);
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        // 其次取 Nginx 透传的真实 IP
        String realIp = httpServletRequest.getHeader(HttpConstants.HEADER_X_REAL_IP);
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        // 无代理头（如本地直连）时退回到连接地址
        return httpServletRequest.getRemoteAddr();
    }
}
