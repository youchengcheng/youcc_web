package com.youcc.blog.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 搜索配置，对应 {@code blog.search.*}。
 * <p>
 * M2 阶段仅用于健康检查与开关判断；Meilisearch 客户端与索引同步在 M4 接入。
 */
@Data
@ConfigurationProperties(prefix = "blog.search")
public class SearchProperties {

    /** 搜索总开关；关闭后搜索走 MySQL FULLTEXT 降级 */
    private boolean enabled = true;

    /** Meilisearch 服务地址 */
    private String host = "http://localhost:7700";

    /** Meilisearch master key */
    private String apiKey = "dev-master-key-change-me";

    /** 索引名 */
    private String indexName = "articles";

    /** 请求超时（毫秒） */
    private int timeoutMs = 1500;
}
