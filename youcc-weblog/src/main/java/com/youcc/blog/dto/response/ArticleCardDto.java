package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文章列表卡片（公开），对应 docs/API.md 3.1 ArticleCard。
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleCardDto {

    /** 文章 ID */
    private Long id;

    /** 文章标题 */
    private String title;

    /** 文章别名，URL 唯一标识 */
    private String slug;

    /** 摘要 */
    private String summary;

    /** 封面地址 */
    private String cover;

    /** 所属分类简要信息，可空 */
    private CategoryBriefDto category;

    /** 标签简要信息列表 */
    private List<TagBriefDto> tags;

    /** 浏览量 */
    private Long views;

    /** 预估阅读分钟数 */
    private Integer readingTime;

    /** 是否置顶 */
    private Boolean isTop;

    /** 是否首页推荐 */
    private Boolean isFeatured;

    /** 发布时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime publishedAt;
}
