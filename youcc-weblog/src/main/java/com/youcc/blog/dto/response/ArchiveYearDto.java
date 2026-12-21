package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 归档响应（对应 API.md 7.3）：按年 → 月 → 文章分组，倒序。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArchiveYearDto {

    /** 年份 */
    private Integer year;

    /** 该年的月份分组（从大到小） */
    private List<ArchiveMonthDto> months;

    /**
     * 月份分组。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ArchiveMonthDto {

        /** 月份 1-12 */
        private Integer month;

        /** 该月已发布文章（按发布时间倒序） */
        private List<ArchiveArticleDto> articles;
    }

    /**
     * 归档文章条目。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ArchiveArticleDto {

        /** 文章 ID */
        private Long id;

        /** 文章标题 */
        private String title;

        /** 文章别名 */
        private String slug;

        /** 发布时间（UTC） */
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
        private LocalDateTime publishedAt;
    }
}
