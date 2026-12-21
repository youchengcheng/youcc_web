package com.youcc.blog.dto.response;

/**
 * 搜索响应头 {@code X-Search-Engine} 取值。
 */
public final class SearchEngine {

    /** 使用 Meilisearch */
    public static final String MEILI = "meili";

    /** 降级到 MySQL FULLTEXT */
    public static final String MYSQL_DEGRADED = "mysql-degraded";

    private SearchEngine() {
    }
}
