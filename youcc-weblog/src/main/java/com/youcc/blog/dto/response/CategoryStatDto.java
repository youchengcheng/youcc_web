package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 分类（公开列表）响应 DTO，含已发布文章数。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryStatDto {

    /** 分类 ID */
    private Long id;

    /** 分类名称 */
    private String name;

    /** 分类别名 */
    private String slug;

    /** 分类描述 */
    private String description;

    /** 该分类下已发布文章数 */
    private Long articleCount;
}
