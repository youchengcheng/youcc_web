package com.youcc.blog.search;

import com.meilisearch.sdk.Client;
import com.meilisearch.sdk.Index;
import com.meilisearch.sdk.SearchRequest;
import com.meilisearch.sdk.model.Searchable;
import com.youcc.blog.config.SearchProperties;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Meilisearch 查询封装：把检索参数交给 SDK，并把命中结果解析为通用结构。
 * <p>
 * 调用方（SearchServiceImpl）在调用前已通过 {@link SearchAvailability} 确认可用；
 * 这里若发生异常会向上抛出，由调用方捕获并降级。
 */
@Slf4j
@Component
public class MeiliSearchClient {

    /** 搜索配置（索引名等） */
    @Resource
    private SearchProperties searchProperties;

    /** Meilisearch 客户端（由 MeiliConfig 创建） */
    @Resource
    private Client meiliClient;

    /**
     * 搜索结果内部结构：documents 为命中文档原始 Map（含高亮字段），
     * estimatedTotal 为总数，tookMs 为 Meilisearch 处理耗时。
     */
    public record Hits(List<Map<String, Object>> documents, long estimatedTotal, long tookMs) {
    }

    /**
     * 执行检索。
     *
     * @param keyword  关键词
     * @param filter   过滤表达式（Meilisearch 语法），可空
     * @param sort     排序（Meilisearch 语法），可空
     * @param page     页码（1 开始）
     * @param size     每页条数
     */
    public Hits search(String keyword, String filter, String sort, int page, int size) {
        // 定位到文章索引
        Index index = meiliClient.index(searchProperties.getIndexName());
        // Meilisearch 用 limit + offset 分页，page 从 1 开始需换算成偏移量
        SearchRequest searchRequest = SearchRequest.builder()
                .q(keyword)
                .limit(size)
                .offset((page - 1) * size)
                // 对标题、摘要、正文做命中高亮，返回结果中会带 <mark> 标签
                .attributesToHighlight(new String[]{"title", "summary", "content"})
                .highlightPreTag("<mark>")
                .highlightPostTag("</mark>")
                .build();
        // 过滤/排序表达式均为 Meilisearch 语法，空值时不设置，避免传入空串被拒绝
        if (filter != null && !filter.isBlank()) {
            searchRequest.setFilter(new String[]{filter});
        }
        if (sort != null && !sort.isBlank()) {
            searchRequest.setSort(new String[]{sort});
        }
        Searchable result = index.search(searchRequest);
        // 命中结果转为通用 Map 列表，保留 SDK 附加的高亮字段
        List<Map<String, Object>> documents = new ArrayList<>();
        if (result.getHits() != null) {
            for (Map<String, Object> hit : result.getHits()) {
                documents.add(hit);
            }
        }
        // Searchable 接口只保证 getHits()；总数暂时用当前页条数近似
        long total = documents.size();
        long took = result.getProcessingTimeMs();
        return new Hits(documents, total, took);
    }
}
