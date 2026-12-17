package com.youcc.blog.security;

import com.youcc.blog.service.TokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * 令牌认证过滤器（Spring Security 标准扩展点）。
 * <p>
 * 从 {@code Authorization: Bearer {token}} 取出令牌，到 Redis 校验：
 * <ul>
 *   <li>令牌有效 → 把用户 ID 放入 SecurityContext；</li>
 *   <li>令牌无效/缺失 → 不设置认证，由 SecurityConfig 决定是否返回 401
 *       （公开接口携带过期令牌也应正常访问）；</li>
 *   <li>Redis 不可用 → 标记请求属性，由 AuthenticationEntryPoint 返回 503 而非 401。</li>
 * </ul>
 * <p>
 * 注意：本类不标注 {@code @Component}，而是由 SecurityConfig 以 {@code @Bean} 方式注册，
 * 避免 Spring Boot 把它额外注册为普通 Servlet 过滤器导致重复执行。
 */
@Slf4j
public class TokenAuthenticationFilter extends OncePerRequestFilter {

    /** 请求属性：认证存储（Redis）不可用 */
    public static final String ATTR_AUTH_UNAVAILABLE = "AUTH_STORE_UNAVAILABLE";

    /** 令牌所在请求头 */
    private static final String HEADER = "Authorization";

    /** Bearer 前缀（含一个空格） */
    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenService tokenService;

    public TokenAuthenticationFilter(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // 取出 Bearer 令牌；没有令牌则跳过校验（公开接口不受影响）
        String token = extractToken(request);
        // 仅当携带令牌且当前尚未认证时才查 Redis
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                // 校验令牌，返回用户 ID（不存在/过期返回 null）
                Long userId = tokenService.resolve(token);
                if (userId != null) {
                    // 构造已认证的 Authentication：principal 为 userId，无权限列表（单管理员无角色体系）
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(userId, null, List.of());
                    // 记录请求来源信息，便于后续扩展审计
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    // 放入 SecurityContext，后续授权判断据此识别为「已登录」
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (DataAccessException e) {
                // Redis 故障：不能误判为「未登录」，标记后由入口点返回 503
                request.setAttribute(ATTR_AUTH_UNAVAILABLE, Boolean.TRUE);
                log.warn("认证存储不可用: {} {}", request.getMethod(), request.getRequestURI(), e);
            }
        }
        // 无论是否认证都继续执行过滤器链
        filterChain.doFilter(request, response);
    }

    /**
     * 从请求头提取 Bearer 令牌，缺失或格式不符返回 null。
     */
    public static String extractToken(HttpServletRequest request) {
        String header = request.getHeader(HEADER);
        // 不是 Bearer 格式 → 无令牌
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        // 去掉前缀并去除首尾空白
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
