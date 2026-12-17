package com.youcc.blog.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.youcc.blog.common.Result;
import com.youcc.blog.common.constant.AuthConstants;
import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.security.TokenAuthenticationFilter;
import com.youcc.blog.service.TokenService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;

/**
 * Spring Security 配置。
 * <ul>
 *   <li>无状态：不建 Session，不用 Cookie；</li>
 *   <li>公开 `/api/**` 与登录接口，其余 `/api/admin/**` 需 Bearer 令牌；</li>
 *   <li>401/403 返回与业务一致的 {@link Result} JSON（过滤器链异常不经过全局异常处理器）；</li>
 *   <li>Redis 不可用时返回 503（AUTH_UNAVAILABLE），不误报「未登录」。</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(AuthProperties.class)
public class SecurityConfig {

    /**
     * 以 Bean 方式注册令牌过滤器，避免 Spring Boot 将其重复注册为普通 Servlet 过滤器。
     */
    @Bean
    public TokenAuthenticationFilter tokenAuthenticationFilter(TokenService tokenService) {
        return new TokenAuthenticationFilter(tokenService);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity,
                                                   TokenAuthenticationFilter tokenAuthenticationFilter,
                                                   ObjectMapper objectMapper) throws Exception {
        httpSecurity
                // 无 Cookie，天然免疫 CSRF
                .csrf(AbstractHttpConfigurer::disable)
                // 无状态：不创建 Session，也不读取已有 Session
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 关闭默认表单登录页与 HTTP Basic
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                // 授权规则：登录接口公开，其余管理接口需认证，其他（公开 API、静态资源）全部放行
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/admin/auth/login").permitAll()
                        .requestMatchers("/api/admin/**").authenticated()
                        .anyRequest().permitAll())
                // 未认证（401）与无权限（403）时输出统一响应体
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((httpServletRequest, httpServletResponse, ex) -> {
                            // Redis 不可用 → 503；否则 → 401
                            ErrorCode code = httpServletRequest.getAttribute(AuthConstants.ATTR_AUTH_UNAVAILABLE) != null
                                    ? ErrorCode.AUTH_UNAVAILABLE
                                    : ErrorCode.UNAUTHORIZED;
                            writeError(httpServletResponse, objectMapper, code);
                        })
                        .accessDeniedHandler((httpServletRequest, httpServletResponse, ex) ->
                                writeError(httpServletResponse, objectMapper, ErrorCode.FORBIDDEN)))
                // 令牌过滤器放在用户名密码过滤器之前
                .addFilterBefore(tokenAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return httpSecurity.build();
    }

    /**
     * 输出统一响应体。过滤器链中的异常不会进入 @RestControllerAdvice，需在此自行输出。
     */
    private void writeError(HttpServletResponse httpServletResponse, ObjectMapper objectMapper, ErrorCode errorCode)
            throws IOException {
        // HTTP 状态码与业务码保持一致
        httpServletResponse.setStatus(errorCode.getHttpStatus().value());
        // 显式指定 UTF-8，避免中文乱码
        httpServletResponse.setContentType("application/json;charset=UTF-8");
        // 输出统一响应体
        objectMapper.writeValue(httpServletResponse.getWriter(), Result.fail(errorCode));
    }
}
