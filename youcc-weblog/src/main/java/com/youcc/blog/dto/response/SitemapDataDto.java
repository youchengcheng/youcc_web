package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * sitemap 数据响应（对应 API.md 7.4）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SitemapDataDto {

    /** 已发布文章（slug + 更新时间） */
    private List<ArticleItem> articles;

    /** 分类 slug 列表 */
    private List<String> categories;

    /** 标签 slug 列表 */
    private List<String> tags;

    /**
     * 文章条目。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ArticleItem {

        /** 文章别名 */
        private String slug;

        /** 更新时间（UTC） */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
        private LocalDateTime updatedAt;
    }
}
