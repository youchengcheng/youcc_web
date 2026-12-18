package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 标签（管理端）响应 DTO，含文章数与创建时间。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TagDto {

    /** 标签 ID */
    private Long id;

    /** 标签名称 */
    private String name;

    /** 标签别名 */
    private String slug;

    /** 该标签下文章数（含草稿） */
    private Long articleCount;

    /** 创建时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime createdAt;
}
