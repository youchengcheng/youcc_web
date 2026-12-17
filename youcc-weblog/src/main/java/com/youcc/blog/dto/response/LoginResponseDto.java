package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * 登录响应 DTO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponseDto {

    /** 访问令牌，前端保存并在请求头携带 Authorization: Bearer {token} */
    private String token;

    /** 令牌过期时间（UTC，yyyy-MM-dd HH:mm:ss），前端据此判断是否临近过期 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private Instant expiresAt;

    /** 当前登录用户信息 */
    private UserBriefDto user;
}
