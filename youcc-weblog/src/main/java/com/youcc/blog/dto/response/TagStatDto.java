package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 标签（公开列表）响应 DTO，含已发布文章数。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TagStatDto {

    /** 标签 ID */
    private Long id;

    /** 标签名称 */
    private String name;

    /** 标签别名 */
    private String slug;

    /** 该标签下已发布文章数 */
    private Long articleCount;
}
