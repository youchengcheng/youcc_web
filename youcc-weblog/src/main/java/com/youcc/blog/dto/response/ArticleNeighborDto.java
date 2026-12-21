package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 相邻文章/相关文章简要信息：{ slug, title }。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleNeighborDto {

    /** 文章别名 */
    private String slug;

    /** 文章标题 */
    private String title;
}
