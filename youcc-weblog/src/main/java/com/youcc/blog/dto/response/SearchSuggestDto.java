package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 搜索联想响应（API.md 6.2）：最多 5 个标题 + 3 个标签。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchSuggestDto {

    /** 标题联想 */
    private List<TitleItem> titles;

    /** 标签联想 */
    private List<TagItem> tags;

    /**
     * 标题联想项。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TitleItem {
        /** 文章别名 */
        private String slug;
        /** 文章标题 */
        private String title;
    }

    /**
     * 标签联想项。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TagItem {
        /** 标签别名 */
        private String slug;
        /** 标签名称 */
        private String name;
    }
}
