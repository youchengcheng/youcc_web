package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 分类（管理端）响应 DTO，含排序值与文章数。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryDto {

    /** 分类 ID */
    private Long id;

    /** 分类名称 */
    private String name;

    /** 分类别名 */
    private String slug;

    /** 分类描述 */
    private String description;

    /** 排序值，越小越靠前 */
    private Integer sort;

    /** 该分类下文章数（含草稿） */
    private Long articleCount;

    /** 创建时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime createdAt;

    /** 更新时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime updatedAt;
}
