package com.youcc.blog.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 置顶状态修改请求 DTO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleTopRequestDto {

    /** 是否置顶 */
    @NotNull(message = "置顶状态不能为空")
    private Boolean isTop;
}
