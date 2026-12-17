package com.youcc.blog.service;

import com.youcc.blog.dto.request.ChangePasswordRequestDto;
import com.youcc.blog.dto.request.LoginRequestDto;
import com.youcc.blog.dto.response.LoginResponseDto;
import com.youcc.blog.dto.response.UserBriefDto;

/**
 * 认证服务接口。
 */
public interface AuthService {

    /**
     * 登录：校验用户名密码，更新最后登录时间，签发令牌。
     * <p>
     * 用户名不存在与密码错误返回同一提示，避免泄露账号是否存在。
     * 按客户端 IP 做登录限流与连续失败锁定。
     *
     * @param loginRequestDto 登录请求
     * @param clientIp        客户端 IP（限流与失败锁定维度）
     */
    LoginResponseDto login(LoginRequestDto loginRequestDto, String clientIp);

    /**
     * 登出：吊销当前令牌。
     */
    void logout(String token);

    /**
     * 当前登录用户信息。
     */
    UserBriefDto me(Long userId);

    /**
     * 修改密码：校验原密码 → 更新密码 → 吊销该用户全部令牌。
     */
    void changePassword(Long userId, ChangePasswordRequestDto changePasswordRequestDto);
}
