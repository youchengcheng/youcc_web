package com.youcc.blog.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 新建/更新文章请求 DTO（全量覆盖）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleSaveRequestDto {

    /** 文章标题 */
    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题长度不能超过 200")
    private String title;

    /** 文章别名；为空时自动生成（更新时为空则保留原 slug） */
    @Pattern(regexp = "^$|^[a-z0-9-]{1,200}$", message = "文章别名仅支持小写字母、数字和 -，长度 1-200")
    private String slug;

    /** 摘要，为空时由服务端取正文前 120 字回退 */
    @Size(max = 500, message = "摘要长度不能超过 500")
    private String summary;

    /** Markdown 源码 */
    @NotNull(message = "内容不能为空")
    private String contentMd;

    /** 封面地址 */
    @Size(max = 500, message = "封面地址长度不能超过 500")
    private String cover;

    /** 所属分类 ID，可空 */
    private Long categoryId;

    /** 标签 ID 列表 */
    private List<Long> tagIds;

    /** 是否允许评论，不传默认 true */
    private Boolean allowComment;

    /** 是否置顶，不传默认 false */
    private Boolean isTop;

    /** 是否首页推荐，不传默认 false */
    private Boolean isFeatured;

    /** 状态：0=草稿 1=已发布，不传默认 0 */
    @Min(value = 0, message = "状态只能为 0 或 1")
    @Max(value = 1, message = "状态只能为 0 或 1")
    private Integer status;
}
