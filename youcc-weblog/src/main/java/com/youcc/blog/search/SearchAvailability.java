package com.youcc.blog.search;

import com.meilisearch.sdk.Client;
import com.youcc.blog.config.SearchProperties;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Meilisearch 可用性探测（带 30 秒缓存）。
 * <p>
 * 搜索请求与健康检查都通过它判断是否降级，避免每个请求都去探测 Meilisearch。
 */
@Slf4j
@Component
public class SearchAvailability {

    /** 探测结果缓存时长（毫秒） */
    private static final long CACHE_MILLIS = 30_000L;

    /** 搜索配置（enabled 开关） */
    @Resource
    private SearchProperties searchProperties;

    /** Meilisearch 客户端 */
    @Resource
    private Client meiliClient;

    /** 上次探测时间 */
    private volatile long checkedAt = 0L;

    /** 上次探测结果 */
    private volatile boolean healthy = false;

    /**
     * 搜索是否可用：开关开启且 Meilisearch 健康。结果缓存 30 秒。
     */
    public boolean isAvailable() {
        // 开关关闭视为不可用，直接返回，不探测也不缓存
        if (!searchProperties.isEnabled()) {
            return false;
        }
        long now = System.currentTimeMillis();
        // 30 秒内直接复用上次探测结果，避免每个请求都访问 Meilisearch
        if (now - checkedAt < CACHE_MILLIS) {
            return healthy;
        }
        // 缓存过期：重新探测并刷新时间戳
        healthy = probe();
        checkedAt = now;
        return healthy;
    }

    /**
     * 强制探测一次 Meilisearch 健康状态。
     */
    public boolean probe() {
        if (!searchProperties.isEnabled()) {
            return false;
        }
        try {
            return meiliClient.isHealthy();
        } catch (Exception e) {
            // 网络不通/超时等统一按不可用处理，由调用方降级
            log.warn("Meilisearch 健康探测失败: {}", e.toString());
            return false;
        }
    }

    /**
     * 清除探测缓存（重建完成后调用，让下一次请求立即重新探测）。
     */
    public void invalidate() {
        checkedAt = 0L;
    }
}
