package com.youcc.blog.search;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.youcc.blog.common.constant.ArticleConstants;
import com.youcc.blog.common.constant.RedisKeyConstants;
import com.youcc.blog.entity.Article;
import com.youcc.blog.mapper.ArticleMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

/**
 * 全量重建异步执行器。
 * <p>
 * 单独成 Bean 是为了让 {@code @Async} 经过 Spring 代理生效（同类内部调用不会代理）。
 */
@Slf4j
@Component
public class SearchRebuildRunner {

    /** 每批条数 */
    private static final int BATCH_SIZE = 500;

    @Resource
    private SearchSyncService searchSyncService;

    @Resource
    private SearchRebuildState rebuildState;

    @Resource
    private SearchAvailability searchAvailability;

    @Resource
    private ArticleMapper articleMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 异步全量重建：清空旧文档 → 分批写入已发布文章 → 记录进度与完成时间 → 释放锁。
     */
    @Async("searchSyncExecutor")
    public void run() {
        try {
            Long total = articleMapper.selectCount(
                    Wrappers.<Article>lambdaQuery().eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED));
            int totalCount = total == null ? 0 : total.intValue();
            rebuildState.setTotal(totalCount);

            // 先清空索引，避免已删除文章残留
            searchSyncService.deleteAllDocuments();

            int processed = 0;
            int page = 1;
            while (true) {
                // 分批查询已发布文章（按 id 升序）
                List<Article> batch = articleMapper.selectPage(
                                new Page<>(page, BATCH_SIZE),
                                Wrappers.<Article>lambdaQuery()
                                        .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED)
                                        .orderByAsc(Article::getId))
                        .getRecords();
                if (batch.isEmpty()) {
                    break;
                }
                searchSyncService.addDocumentsBatch(searchSyncService.toDocuments(batch));
                processed += batch.size();
                rebuildState.setProcessed(processed);
                if (batch.size() < BATCH_SIZE) {
                    break;
                }
                page++;
            }
            rebuildState.finishSuccess();
            // 记录上次全量重建时间（UTC 毫秒时间戳）
            stringRedisTemplate.opsForValue().set(RedisKeyConstants.SEARCH_REBUILD_LAST,
                    String.valueOf(System.currentTimeMillis()));
            searchAvailability.invalidate();
            log.info("搜索索引全量重建完成，共处理 {} 条", processed);
        } catch (Exception e) {
            rebuildState.finishError(e.getMessage());
            log.error("搜索索引全量重建失败: {}", e.toString());
        } finally {
            // 释放 Redis 重建锁
            stringRedisTemplate.delete(RedisKeyConstants.SEARCH_REBUILD_LOCK);
        }
    }
}
