package com.youcc.blog.dto.request;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 草稿自动保存请求 DTO：只包含轻量字段，不做严格 slug 校验、不渲染 HTML、不触发索引。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleDraftRequestDto {

    /** 文章标题 */
    @Size(max = 200, message = "标题长度不能超过 200")
    private String title;

    /** Markdown 源码 */
    private String contentMd;

    /** 摘要 */
    @Size(max = 500, message = "摘要长度不能超过 500")
    private String summary;

    /** 封面地址 */
    @Size(max = 500, message = "封面地址长度不能超过 500")
    private String cover;

    /** 所属分类 ID */
    private Long categoryId;

    /** 标签 ID 列表；为 null 时不改动关联，传空列表则清空 */
    private List<Long> tagIds;
}
