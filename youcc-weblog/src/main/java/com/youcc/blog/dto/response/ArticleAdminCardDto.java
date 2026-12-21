package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 管理端文章列表卡片：在 ArticleCard 基础上附加状态与删除标记。
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ArticleAdminCardDto extends ArticleCardDto {

    /** 状态：0=草稿 1=已发布 */
    private Integer status;

    /** 逻辑删除标记（列表已排除已删除文章，恒为 false） */
    private Boolean deleted;
}
