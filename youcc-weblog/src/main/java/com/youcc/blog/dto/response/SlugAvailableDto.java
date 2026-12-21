package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * slug 可用性检查响应：{ available, suggested }。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlugAvailableDto {

    /** 该 slug 是否可用 */
    private Boolean available;

    /** 冲突时的建议值（仅 suggest=1 且冲突时返回），否则为 null */
    private String suggested;
}
