package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 相关文章响应项（对应 API.md 5.3）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelatedArticleDto {

    /** 文章别名 */
    private String slug;

    /** 文章标题 */
    private String title;

    /** 封面地址 */
    private String cover;

    /** 发布时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime publishedAt;
}
