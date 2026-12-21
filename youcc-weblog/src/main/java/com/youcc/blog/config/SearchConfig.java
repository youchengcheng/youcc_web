package com.youcc.blog.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 搜索配置注册。Meilisearch 客户端等 Bean 在 M4 接入时加在这里。
 */
@Configuration
@EnableConfigurationProperties(SearchProperties.class)
public class SearchConfig {
}
