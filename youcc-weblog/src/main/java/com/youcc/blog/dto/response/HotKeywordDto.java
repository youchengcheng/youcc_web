package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 热门搜索词（API.md 6.3）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotKeywordDto {

    /** 关键词 */
    private String keyword;

    /** 搜索次数 */
    private Long count;
}
