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

    /** 索引同步服务（清空索引、转换并批量写入文档） */
    @Resource
    private SearchSyncService searchSyncService;

    /** 重建进度状态（供后台查询） */
    @Resource
    private SearchRebuildState rebuildState;

    /** Meilisearch 可用性（重建完成后刷新缓存） */
    @Resource
    private SearchAvailability searchAvailability;

    /** 文章 Mapper（分页读取已发布文章） */
    @Resource
    private ArticleMapper articleMapper;

    /** Redis 客户端（记录上次重建时间、释放重建锁） */
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 异步全量重建：清空旧文档 → 分批写入已发布文章 → 记录进度与完成时间 → 释放锁。
     */
    @Async("searchSyncExecutor")
    public void run() {
        try {
            // 统计已发布文章总数，作为进度分母
            Long total = articleMapper.selectCount(
                    Wrappers.<Article>lambdaQuery().eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED));
            int totalCount = total == null ? 0 : total.intValue();
            rebuildState.setTotal(totalCount);

            // 先清空索引，避免已删除文章残留
            searchSyncService.deleteAllDocuments();

            int processed = 0;
            int page = 1;
            while (true) {
                // 按 id 升序分页读取已发布文章，保证分批遍历顺序稳定
                List<Article> batch = articleMapper.selectPage(
                                new Page<>(page, BATCH_SIZE),
                                Wrappers.<Article>lambdaQuery()
                                        .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED)
                                        .orderByAsc(Article::getId))
                        .getRecords();
                if (batch.isEmpty()) {
                    break;
                }
                // 批量转换（一次性查分类与标签）并写入 Meilisearch
                searchSyncService.addDocumentsBatch(searchSyncService.toDocuments(batch));
                processed += batch.size();
                rebuildState.setProcessed(processed);
                // 不足一批说明已到末尾
                if (batch.size() < BATCH_SIZE) {
                    break;
                }
                page++;
            }
            rebuildState.finishSuccess();
            // 记录上次全量重建时间（UTC 毫秒时间戳）
            stringRedisTemplate.opsForValue().set(RedisKeyConstants.SEARCH_REBUILD_LAST,
                    String.valueOf(System.currentTimeMillis()));
            // 清掉可用性缓存，让下一次搜索立即重新探测
            searchAvailability.invalidate();
            log.info("搜索索引全量重建完成，共处理 {} 条", processed);
        } catch (Exception e) {
            rebuildState.finishError(e.getMessage());
            log.error("搜索索引全量重建失败: {}", e.toString());
        } finally {
            // 释放 Redis 重建锁（无论成功失败都要释放）
            stringRedisTemplate.delete(RedisKeyConstants.SEARCH_REBUILD_LOCK);
        }
    }
}
