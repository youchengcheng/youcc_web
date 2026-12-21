package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端文章编辑详情：包含 Markdown 源码、分类/标签 ID 与时间字段，供后台编辑器回显。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleAdminDetailDto {

    /** 文章 ID */
    private Long id;

    /** 文章标题 */
    private String title;

    /** 文章别名 */
    private String slug;

    /** 摘要 */
    private String summary;

    /** Markdown 源码（仅管理端返回） */
    private String contentMd;

    /** 渲染并清洗后的 HTML */
    private String contentHtml;

    /** 封面地址 */
    private String cover;

    /** 所属分类 ID，可空 */
    private Long categoryId;

    /** 所属分类简要信息，可空 */
    private CategoryBriefDto category;

    /** 标签 ID 列表 */
    private List<Long> tagIds;

    /** 标签简要信息列表 */
    private List<TagBriefDto> tags;

    /** 状态：0=草稿 1=已发布 */
    private Integer status;

    /** 是否允许评论 */
    private Boolean allowComment;

    /** 是否置顶 */
    private Boolean isTop;

    /** 是否首页推荐 */
    private Boolean isFeatured;

    /** 浏览量 */
    private Long views;

    /** 预估阅读分钟数 */
    private Integer readingTime;

    /** 发布时间（UTC），草稿为空 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime publishedAt;

    /** 创建时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime createdAt;

    /** 更新时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime updatedAt;
}
