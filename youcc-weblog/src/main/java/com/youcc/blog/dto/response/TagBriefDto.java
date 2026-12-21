package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 标签简要信息，用于文章卡片/详情的 tags 字段。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TagBriefDto {

    /** 标签 ID */
    private Long id;

    /** 标签名称 */
    private String name;

    /** 标签别名 */
    private String slug;
}
