package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 搜索索引状态（API.md 14.1）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IndexStatusDto {

    /** 搜索开关是否启用 */
    private Boolean enabled;

    /** Meilisearch 是否健康 */
    private Boolean healthy;

    /** 索引名 */
    private String index;

    /** 索引内文档数 */
    private Long documents;

    /** MySQL 已发布文章数 */
    private Long publishedArticles;

    /** 上次全量重建完成时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime lastRebuildAt;

    /** 是否降级（关闭或不可用） */
    private Boolean degraded;
}
