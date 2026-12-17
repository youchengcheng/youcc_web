package com.youcc.blog.dto.response;

import com.youcc.blog.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户简要信息 DTO，用于登录响应与 /auth/me，永不包含密码。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserBriefDto {

    private Long id;

    private String username;

    private String nickname;

    private String avatar;

    /** 从实体转换为 DTO，剔除敏感字段 */
    public static UserBriefDto of(User user) {
        return UserBriefDto.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .avatar(user.getAvatar())
                .build();
    }
}
