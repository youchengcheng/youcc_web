package com.youcc.blog.controller.admin;

import com.youcc.blog.common.Result;
import com.youcc.blog.dto.request.ChangePasswordRequestDto;
import com.youcc.blog.dto.request.LoginRequestDto;
import com.youcc.blog.dto.response.LoginResponseDto;
import com.youcc.blog.dto.response.UserBriefDto;
import com.youcc.blog.security.ClientIpUtils;
import com.youcc.blog.security.TokenAuthenticationFilter;
import com.youcc.blog.service.AuthService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端认证接口。
 */
@RestController
@RequestMapping("/api/admin/auth")
public class AuthController {

    @Resource
    private AuthService authService;

    /**
     * 登录。公开接口，无需令牌。
     */
    @PostMapping("/login")
    public Result<LoginResponseDto> login(@Valid @RequestBody LoginRequestDto loginRequestDto,
                                          HttpServletRequest httpServletRequest) {
        // @Valid 校验失败由全局异常处理器转为 40001 + fields
        // 取客户端 IP 用于登录限流与失败锁定
        String clientIp = ClientIpUtils.getClientIp(httpServletRequest);
        return Result.ok(authService.login(loginRequestDto, clientIp));
    }

    /**
     * 登出：吊销当前令牌。
     */
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest httpServletRequest) {
        // 从 Authorization 头取出令牌交给服务层吊销
        authService.logout(TokenAuthenticationFilter.extractToken(httpServletRequest));
        return Result.ok();
    }

    /**
     * 当前登录用户。
     * <p>
     * {@code @AuthenticationPrincipal} 注入的是过滤器放入 SecurityContext 的 principal（用户 ID）。
     */
    @GetMapping("/me")
    public Result<UserBriefDto> me(@AuthenticationPrincipal Long userId) {
        return Result.ok(authService.me(userId));
    }

    /**
     * 修改密码，成功后所有设备的登录令牌失效。
     */
    @PutMapping("/password")
    public Result<Void> changePassword(@AuthenticationPrincipal Long userId,
                                       @Valid @RequestBody ChangePasswordRequestDto changePasswordRequestDto) {
        authService.changePassword(userId, changePasswordRequestDto);
        return Result.ok();
    }
}
