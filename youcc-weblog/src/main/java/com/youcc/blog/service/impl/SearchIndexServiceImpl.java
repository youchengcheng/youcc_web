package com.youcc.blog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.meilisearch.sdk.Client;
import com.meilisearch.sdk.Index;
import com.meilisearch.sdk.model.TaskInfo;
import com.youcc.blog.common.constant.ArticleConstants;
import com.youcc.blog.common.constant.RedisKeyConstants;
import com.youcc.blog.config.SearchProperties;
import com.youcc.blog.dto.response.IndexStatusDto;
import com.youcc.blog.dto.response.RebuildProgressDto;
import com.youcc.blog.dto.response.RebuildTaskDto;
import com.youcc.blog.entity.Article;
import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.exception.BizException;
import com.youcc.blog.mapper.ArticleMapper;
import com.youcc.blog.search.SearchAvailability;
import com.youcc.blog.search.SearchRebuildRunner;
import com.youcc.blog.search.SearchRebuildState;
import com.youcc.blog.search.SearchSyncService;
import com.youcc.blog.service.SearchIndexService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 搜索索引管理服务实现（API.md 第 14 章）。
 */
@Slf4j
@Service
public class SearchIndexServiceImpl implements SearchIndexService {

    /** 全量重建每批条数 */
    private static final int REBUILD_BATCH_SIZE = 500;

    /** 重建锁过期时间（分钟），防止异常退出后死锁 */
    private static final long REBUILD_LOCK_MINUTES = 10L;

    @Resource
    private SearchProperties searchProperties;

    @Resource
    private SearchAvailability searchAvailability;

    @Resource
    private SearchSyncService searchSyncService;

    @Resource
    private SearchRebuildState rebuildState;

    @Resource
    private SearchRebuildRunner rebuildRunner;

    @Resource
    private Client meiliClient;

    @Resource
    private ArticleMapper articleMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public IndexStatusDto status() {
        boolean enabled = searchProperties.isEnabled();
        boolean healthy = enabled && searchAvailability.probe();
        String indexName = searchProperties.getIndexName();
        long documents = 0L;
        if (healthy) {
            try {
                Index index = meiliClient.index(indexName);
                documents = index.getStats().getNumberOfDocuments();
            } catch (Exception e) {
                log.warn("读取 Meilisearch 索引统计失败: {}", e.toString());
            }
        }
        Long published = articleMapper.selectCount(
                Wrappers.<Article>lambdaQuery().eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED));
        LocalDateTime lastRebuildAt = null;
        try {
            String last = stringRedisTemplate.opsForValue().get(RedisKeyConstants.SEARCH_REBUILD_LAST);
            if (last != null && !last.isBlank()) {
                lastRebuildAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(Long.parseLong(last)), ZoneOffset.UTC);
            }
        } catch (Exception e) {
            log.debug("读取上次重建时间失败: {}", e.toString());
        }
        return IndexStatusDto.builder()
                .enabled(enabled)
                .healthy(healthy)
                .index(indexName)
                .documents(documents)
                .publishedArticles(published == null ? 0L : published)
                .lastRebuildAt(lastRebuildAt)
                .degraded(!healthy)
                .build();
    }

    @Override
    public RebuildTaskDto rebuild() {
        if (!searchProperties.isEnabled()) {
            throw new BizException(ErrorCode.SEARCH_UNAVAILABLE, "搜索功能未启用");
        }
        // Redis 锁防并发重建（10 分钟过期兜底）
        Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(
                RedisKeyConstants.SEARCH_REBUILD_LOCK, "1", REBUILD_LOCK_MINUTES, TimeUnit.MINUTES);
        if (!Boolean.TRUE.equals(locked)) {
            throw new BizException(ErrorCode.CONFLICT, "全量重建正在进行中");
        }
        // 进程内并发保护
        if (!rebuildState.tryStart()) {
            stringRedisTemplate.delete(RedisKeyConstants.SEARCH_REBUILD_LOCK);
            throw new BizException(ErrorCode.CONFLICT, "全量重建正在进行中");
        }
        long epochSecond = System.currentTimeMillis() / 1000;
        LocalDateTime startedAt = LocalDateTime.now();
        String taskId = "rebuild-" + epochSecond;
        // 异步执行重建（通过独立 Bean 调用，确保 @Async 生效）
        rebuildRunner.run();
        return RebuildTaskDto.builder().taskId(taskId).startedAt(startedAt).build();
    }

    @Override
    public void rebuildArticle(String slug) {
        if (!searchProperties.isEnabled()) {
            throw new BizException(ErrorCode.SEARCH_UNAVAILABLE, "搜索功能未启用");
        }
        Article article = articleMapper.selectOne(Wrappers.<Article>lambdaQuery().eq(Article::getSlug, slug));
        if (article == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        searchSyncService.rebuildArticle(article);
    }

    @Override
    public void deleteArticle(String slug) {
        if (!searchProperties.isEnabled()) {
            throw new BizException(ErrorCode.SEARCH_UNAVAILABLE, "搜索功能未启用");
        }
        Article article = articleMapper.selectOne(Wrappers.<Article>lambdaQuery().eq(Article::getSlug, slug));
        if (article == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        searchSyncService.deleteDocument(article.getId());
    }

    @Override
    public RebuildProgressDto rebuildProgress() {
        return RebuildProgressDto.builder()
                .running(rebuildState.isRunning())
                .processed(rebuildState.getProcessed())
                .total(rebuildState.getTotal())
                .startedAt(toDateTime(rebuildState.getStartedAt()))
                .finishedAt(toDateTime(rebuildState.getFinishedAt()))
                .error(rebuildState.getError())
                .build();
    }

    private LocalDateTime toDateTime(Long epochMillis) {
        return epochMillis == null
                ? null
                : LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneOffset.UTC);
    }
}
