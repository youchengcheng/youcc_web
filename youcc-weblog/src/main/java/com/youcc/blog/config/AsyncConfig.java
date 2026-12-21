package com.youcc.blog.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步任务配置。
 * <p>
 * 搜索索引同步使用独立的单线程有界队列执行器：队列满时丢弃最旧任务，
 * 避免 Meilisearch 故障或写入过慢拖垮请求线程（DEVELOPMENT.md 8.3.3）。
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    /**
     * 搜索索引同步线程池：有界队列 200，拒绝策略 DiscardOldest。
     */
    @Bean("searchSyncExecutor")
    public ThreadPoolTaskExecutor searchSyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("search-sync-");
        // 队列满时丢弃最旧任务，保留最新状态（后续可后台单条重建兜底）
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardOldestPolicy());
        executor.initialize();
        return executor;
    }
}
