package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 分类简要信息，用于文章卡片/详情的 category 字段。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryBriefDto {

    /** 分类 ID */
    private Long id;

    /** 分类名称 */
    private String name;

    /** 分类别名 */
    private String slug;
}
