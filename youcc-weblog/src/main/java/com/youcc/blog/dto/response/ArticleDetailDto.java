package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.util.List;

/**
 * 文章详情（公开），在 ArticleCard 基础上增加正文 HTML、评论开关、前后篇与相关文章。
 * 不返回 contentMd（仅管理端返回）。
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ArticleDetailDto extends ArticleCardDto {

    /** 渲染并清洗后的 HTML，前台直接 v-html 输出 */
    private String contentHtml;

    /** 是否允许评论 */
    private Boolean allowComment;

    /** 上一篇（更早发布），无则为 null */
    private ArticleNeighborDto prev;

    /** 下一篇（更晚发布），无则为 null */
    private ArticleNeighborDto next;

    /** 相关文章（降级路径：同标签按浏览量降序） */
    private List<ArticleNeighborDto> related;
}
