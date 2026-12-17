package com.youcc.blog.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 新增/更新分类请求 DTO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategorySaveRequestDto {

    /** 分类名称 */
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称长度不能超过 50")
    private String name;

    /** 分类别名，URL 唯一标识 */
    @NotBlank(message = "分类别名不能为空")
    @Pattern(regexp = "^[a-z0-9-]{1,100}$", message = "分类别名仅支持小写字母、数字和 -，长度 1-100")
    private String slug;

    /** 分类描述 */
    @Size(max = 255, message = "分类描述长度不能超过 255")
    private String description;

    /** 排序值，越小越靠前，不传默认 0 */
    @Min(value = 0, message = "排序值不能为负数")
    private Integer sort;
}
