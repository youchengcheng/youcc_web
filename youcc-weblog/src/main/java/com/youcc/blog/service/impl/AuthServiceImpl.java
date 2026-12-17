package com.youcc.blog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.youcc.blog.dto.request.ChangePasswordRequestDto;
import com.youcc.blog.dto.request.LoginRequestDto;
import com.youcc.blog.dto.response.LoginResponseDto;
import com.youcc.blog.dto.response.UserBriefDto;
import com.youcc.blog.entity.User;
import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.exception.BizException;
import com.youcc.blog.mapper.UserMapper;
import com.youcc.blog.security.LoginAttemptService;
import com.youcc.blog.service.AuthService;
import com.youcc.blog.service.TokenService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 认证服务实现。
 * <p>
 * 登录校验使用 Spring Security 提供的 BCryptPasswordEncoder；
 * 令牌的签发/校验/吊销由 {@link TokenServiceImpl} 完成，服务端无状态依赖 Session。
 */
@Slf4j
@Service
public class AuthServiceImpl implements AuthService {

    @Resource
    private UserMapper userMapper;

    @Resource
    private BCryptPasswordEncoder passwordEncoder;

    @Resource
    private TokenServiceImpl tokenService;

    @Resource
    private LoginAttemptService loginAttemptService;

    @Override
    public LoginResponseDto login(LoginRequestDto loginRequestDto, String clientIp) {
        // 先做限流与锁定检查：处于锁定或超频直接返回 42901
        loginAttemptService.checkAllowed(clientIp);

        // 按用户名查询管理员（username 唯一）
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, loginRequestDto.getUsername()));

        // 用户不存在或密码不匹配返回同一提示，避免泄露账号是否存在
        if (user == null || !passwordEncoder.matches(loginRequestDto.getPassword(), user.getPassword())) {
            // 记录一次失败：连续 10 次锁定 15 分钟
            loginAttemptService.recordFailure(clientIp);

            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        // 登录成功：清除该 IP 的连续失败计数
        loginAttemptService.recordSuccess(clientIp);

        // 只更新 last_login_at，其他字段保持不变（MyBatis-Plus 默认忽略 null 字段）
        userMapper.updateById(User.builder()
                .id(user.getId())
                .lastLoginAt(LocalDateTime.now())
                .build());

        // 签发令牌（写入 Redis，带有效期）
        TokenService.IssuedToken issued = tokenService.issue(user.getId());
        log.info("管理员登录成功 username={}", user.getUsername());
        // 组装响应：令牌、过期时间、脱敏后的用户信息
        return LoginResponseDto.builder()
                .token(issued.value())
                .expiresAt(issued.expiresAt())
                .user(UserBriefDto.of(user))
                .build();
    }

    @Override
    public void logout(String token) {
        // 删除 Redis 中的令牌副本，立即失效
        tokenService.revoke(token);
    }

    @Override
    public UserBriefDto me(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户不存在");
        }
        // 转为不含密码的 DTO
        return UserBriefDto.of(user);
    }

    @Override
    public void changePassword(Long userId, ChangePasswordRequestDto changePasswordRequestDto) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户不存在");
        }
        // 校验原密码
        if (!passwordEncoder.matches(changePasswordRequestDto.getOldPassword(), user.getPassword())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "原密码错误");
        }

        // 写入新密码哈希与更新时间
        userMapper.updateById(User.builder()
                .id(userId)
                .password(passwordEncoder.encode(changePasswordRequestDto.getNewPassword()))
                .updatedAt(LocalDateTime.now())
                .build());
        // 吊销该用户全部令牌，强制所有设备重新登录
        tokenService.revokeAll(userId);
        log.info("管理员密码已修改，全部登录令牌已吊销 userId={}", userId);
    }
}
