package com.youcc.blog.config;

import com.meilisearch.sdk.Client;
import com.meilisearch.sdk.Config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Meilisearch 客户端配置。
 * <p>
 * 构造 Client 不会发起网络请求，Meilisearch 未启动时应用照常启动；
 * 真正的连接在搜索/同步时发生，失败由 SearchService 降级处理。
 */
@Configuration
public class MeiliConfig {

    /**
     * Meilisearch 客户端（master key 鉴权）。搜索开关关闭时仍创建，但业务层不会调用。
     */
    @Bean
    public Client meiliClient(SearchProperties properties) {
        return new Client(new Config(properties.getHost(), properties.getApiKey()));
    }
}
