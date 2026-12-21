package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 搜索结果分页响应（API.md 6.1）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchResultDto {

    /** 当前页结果 */
    private List<SearchRecordDto> records;

    /** 命中总数 */
    private Long total;

    /** 当前页码 */
    private Integer page;

    /** 每页条数 */
    private Integer size;

    /** 是否走了 MySQL 降级 */
    private Boolean degraded;

    /** 耗时（毫秒） */
    private Long tookMs;
}
