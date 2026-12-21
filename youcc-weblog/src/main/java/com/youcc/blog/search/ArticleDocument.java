package com.youcc.blog.search;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 文章搜索索引文档（Meilisearch 中的一条记录）。
 * <p>
 * 字段与 DEVELOPMENT.md 8.3.2 的索引设置对齐：
 * <ul>
 *   <li>searchable：title、summary、tags、categoryName、content；</li>
 *   <li>filterable：categorySlug、tagSlugs、publishedAt、status；</li>
 *   <li>sortable：publishedAt、views。</li>
 * </ul>
 * 文档主键为 {@code id}（文章 ID）。
 */
@Data
@Builder
public class ArticleDocument {

    /** 文章 ID（主键） */
    private Long id;

    /** 标题 */
    private String title;

    /** 别名 */
    private String slug;

    /** 摘要 */
    private String summary;

    /** 去标记纯文本正文（检索命中与摘要片段来源） */
    private String content;

    /** 分类 ID */
    private Long categoryId;

    /** 分类名称 */
    private String categoryName;

    /** 分类别名（筛选） */
    private String categorySlug;

    /** 标签 ID 列表 */
    private List<Long> tagIds;

    /** 标签名称列表（可检索） */
    private List<String> tags;

    /** 标签别名列表（筛选） */
    private List<String> tagSlugs;

    /** 发布时间（epoch 秒，筛选年份与排序用） */
    private Long publishedAt;

    /** 浏览量（排序用） */
    private Long views;

    /** 状态：1 已发布（草稿不入索引） */
    private Integer status;
}
