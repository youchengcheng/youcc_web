package com.youcc.blog.service;

import com.youcc.blog.dto.response.HotKeywordDto;
import com.youcc.blog.dto.response.SearchResultDto;
import com.youcc.blog.dto.response.SearchSuggestDto;

import java.util.List;

/**
 * 搜索服务接口（对应 API.md 第 6 章）。
 */
public interface SearchService {

    /**
     * 搜索文章：优先 Meilisearch，不可用时降级 MySQL FULLTEXT。
     *
     * @param keyword  检索词，1-64 字符
     * @param category 分类 slug，可空
     * @param tag      标签 slug，可空
     * @param year     发布年份，可空
     * @param sort     排序：relevance / latest / hot
     * @param page     页码，从 1 开始
     * @param size     每页条数（≤50）
     * @return 统一结构的搜索结果（degraded 标识实际引擎）
     */
    SearchResultDto search(String keyword, String category, String tag, Integer year,
                           String sort, int page, int size);

    /**
     * 搜索联想：最多 5 个标题 + 3 个标签；q 长度 &lt;2 返回空。
     */
    SearchSuggestDto suggest(String q);

    /**
     * 热门搜索词：汇总最近 days 天 Redis ZSET，取前 limit 个。
     */
    List<HotKeywordDto> hotKeywords(int days, int limit);

    /**
     * 记录一次检索词（写入当天 ZSET，供热搜榜）。
     */
    void recordKeyword(String keyword);
}
