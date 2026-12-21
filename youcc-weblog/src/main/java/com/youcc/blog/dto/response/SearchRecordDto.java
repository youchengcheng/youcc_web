package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 搜索/`/api/search` 单条结果（API.md 6.1）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchRecordDto {

    /** 文章 ID */
    private Long id;

    /** 标题 */
    private String title;

    /** 别名 */
    private String slug;

    /** 摘要 */
    private String summary;

    /** 命中片段：已转义 HTML，仅含 &lt;mark&gt; 标签 */
    private String snippet;

    /** 分类简要信息 */
    private CategoryBriefDto category;

    /** 标签简要信息列表 */
    private java.util.List<TagBriefDto> tags;

    /** 发布时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime publishedAt;

    /** 浏览量 */
    private Long views;
}
