package com.youcc.blog.search;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.meilisearch.sdk.Client;
import com.meilisearch.sdk.Index;
import com.meilisearch.sdk.model.TaskInfo;
import com.youcc.blog.common.JsonUtils;
import com.youcc.blog.config.SearchProperties;
import com.youcc.blog.entity.Article;
import com.youcc.blog.entity.ArticleTag;
import com.youcc.blog.entity.Category;
import com.youcc.blog.entity.Tag;
import com.youcc.blog.event.ArticleChangedEvent;
import com.youcc.blog.mapper.ArticleMapper;
import com.youcc.blog.mapper.ArticleTagMapper;
import com.youcc.blog.mapper.CategoryMapper;
import com.youcc.blog.mapper.TagMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 搜索索引同步服务。
 * <p>
 * 监听 {@link ArticleChangedEvent}（事务提交后异步执行），把文章变更同步到 Meilisearch：
 * 已发布 → addDocuments 覆盖文档；撤回/删除 → deleteDocument。
 * 同步失败只记录日志，由后台「单条重建 / 全量重建」兜底。
 */
@Slf4j
@Component
public class SearchSyncService {

    /** waitForTask 默认超时（毫秒） */
    private static final long WAIT_TIMEOUT_MS = 10_000L;

    @Resource
    private SearchProperties searchProperties;

    @Resource
    private Client meiliClient;

    @Resource
    private JsonUtils jsonUtils;

    @Resource
    private ArticleMapper articleMapper;

    @Resource
    private ArticleTagMapper articleTagMapper;

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private TagMapper tagMapper;

    /**
     * 处理文章变更事件：事务提交后异步同步索引。
     */
    @Async("searchSyncExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onArticleChanged(ArticleChangedEvent event) {
        if (!searchProperties.isEnabled()) {
            return;
        }
        try {
            String indexName = searchProperties.getIndexName();
            Index index = meiliClient.index(indexName);
            // 删除/撤回：从索引移除文档
            boolean remove = event.action() == ArticleChangedEvent.Action.DELETED
                    || event.action() == ArticleChangedEvent.Action.UNPUBLISHED;
            if (remove) {
                TaskInfo task = index.deleteDocument(String.valueOf(event.articleId()));
                meiliClient.waitForTask(task.getTaskUid());
                log.info("搜索索引删除文档 id={} slug={} action={}", event.articleId(), event.slug(), event.action());
                return;
            }
            // 其他变更：统一按文章最新状态 upsert（草稿不索引）
            Article article = articleMapper.selectById(event.articleId());
            if (article == null || article.getStatus() != 1) {
                TaskInfo task = index.deleteDocument(String.valueOf(event.articleId()));
                meiliClient.waitForTask(task.getTaskUid());
                log.info("搜索索引移除草稿/不存在文档 id={}", event.articleId());
                return;
            }
            ArticleDocument doc = toDocument(article);
            TaskInfo task = index.addDocuments(jsonUtils.toJson(List.of(doc)));
            meiliClient.waitForTask(task.getTaskUid());
            log.info("搜索索引同步文档 id={} slug={} action={}", article.getId(), article.getSlug(), event.action());
        } catch (Exception e) {
            log.warn("搜索索引同步失败 id={} action={}（可后台单条重建修复）: {}",
                    event.articleId(), event.action(), e.toString());
        }
    }

    /**
     * 单条重建：从 MySQL 读取文章并覆盖索引文档；不存在或未发布则删除文档。
     */
    public void rebuildArticle(Article article) {
        if (!searchProperties.isEnabled()) {
            return;
        }
        try {
            Index index = meiliClient.index(searchProperties.getIndexName());
            if (article == null || article.getStatus() != 1) {
                if (article != null) {
                    TaskInfo task = index.deleteDocument(String.valueOf(article.getId()));
                    meiliClient.waitForTask(task.getTaskUid());
                }
                return;
            }
            ArticleDocument doc = toDocument(article);
            TaskInfo task = index.addDocuments(jsonUtils.toJson(List.of(doc)));
            meiliClient.waitForTask(task.getTaskUid());
        } catch (Exception e) {
            log.warn("单条重建索引失败 id={}: {}", article == null ? null : article.getId(), e.toString());
        }
    }

    /**
     * 删除单篇索引文档。
     */
    public void deleteDocument(Long articleId) {
        try {
            Index index = meiliClient.index(searchProperties.getIndexName());
            TaskInfo task = index.deleteDocument(String.valueOf(articleId));
            meiliClient.waitForTask(task.getTaskUid());
        } catch (Exception e) {
            log.warn("删除索引文档失败 id={}: {}", articleId, e.toString());
        }
    }

    /**
     * 批量写入文档（全量重建使用，按批 500 条）。
     */
    public void addDocumentsBatch(List<ArticleDocument> documents) {
        if (documents.isEmpty()) {
            return;
        }
        try {
            Index index = meiliClient.index(searchProperties.getIndexName());
            TaskInfo task = index.addDocuments(jsonUtils.toJson(documents));
            meiliClient.waitForTask(task.getTaskUid());
        } catch (Exception e) {
            throw new IllegalStateException("批量写入索引失败: " + e.getMessage(), e);
        }
    }

    /**
     * 清空索引内全部文档（全量重建前调用，避免已删除文章残留）。
     */
    public void deleteAllDocuments() {
        if (!searchProperties.isEnabled()) {
            return;
        }
        try {
            Index index = meiliClient.index(searchProperties.getIndexName());
            TaskInfo task = index.deleteAllDocuments();
            meiliClient.waitForTask(task.getTaskUid());
        } catch (Exception e) {
            throw new IllegalStateException("清空索引失败: " + e.getMessage(), e);
        }
    }

    /**
     * 文章实体转索引文档（批量查询分类与标签，避免 N+1）。
     */
    public ArticleDocument toDocument(Article article) {
        Category category = article.getCategoryId() == null
                ? null
                : categoryMapper.selectById(article.getCategoryId());

        List<ArticleTag> links = articleTagMapper.selectList(
                Wrappers.<ArticleTag>lambdaQuery().eq(ArticleTag::getArticleId, article.getId()));
        List<Long> tagIds = links.stream().map(ArticleTag::getTagId).toList();
        List<Tag> tags = tagIds.isEmpty() ? List.of() : tagMapper.selectBatchIds(tagIds);

        return ArticleDocument.builder()
                .id(article.getId())
                .title(article.getTitle())
                .slug(article.getSlug())
                .summary(article.getSummary())
                .content(article.getContentPlain())
                .categoryId(article.getCategoryId())
                .categoryName(category == null ? null : category.getName())
                .categorySlug(category == null ? null : category.getSlug())
                .tagIds(tags.stream().map(Tag::getId).toList())
                .tags(tags.stream().map(Tag::getName).toList())
                .tagSlugs(tags.stream().map(Tag::getSlug).toList())
                .publishedAt(article.getPublishedAt() == null
                        ? null
                        : article.getPublishedAt().toEpochSecond(ZoneOffset.UTC))
                .views(article.getViews())
                .status(article.getStatus())
                .build();
    }

    /**
     * 批量把文章实体转换为索引文档（全量重建用，一次批量查分类与标签）。
     */
    public List<ArticleDocument> toDocuments(List<Article> articles) {
        if (articles.isEmpty()) {
            return List.of();
        }
        List<Long> articleIds = articles.stream().map(Article::getId).toList();

        Set<Long> categoryIds = articles.stream()
                .map(Article::getCategoryId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Category> categoryMap = new LinkedHashMap<>();
        if (!categoryIds.isEmpty()) {
            for (Category category : categoryMapper.selectBatchIds(categoryIds)) {
                categoryMap.put(category.getId(), category);
            }
        }

        List<ArticleTag> links = articleTagMapper.selectList(
                Wrappers.<ArticleTag>lambdaQuery().in(ArticleTag::getArticleId, articleIds));
        Map<Long, List<Long>> tagIdMap = new LinkedHashMap<>();
        for (ArticleTag link : links) {
            tagIdMap.computeIfAbsent(link.getArticleId(), k -> new ArrayList<>()).add(link.getTagId());
        }
        Set<Long> allTagIds = tagIdMap.values().stream().flatMap(List::stream).collect(Collectors.toSet());
        Map<Long, Tag> tagMap = new LinkedHashMap<>();
        if (!allTagIds.isEmpty()) {
            for (Tag tag : tagMapper.selectBatchIds(allTagIds)) {
                tagMap.put(tag.getId(), tag);
            }
        }

        List<ArticleDocument> documents = new ArrayList<>(articles.size());
        for (Article article : articles) {
            Category category = article.getCategoryId() == null ? null : categoryMap.get(article.getCategoryId());
            List<Tag> tags = tagIdMap.getOrDefault(article.getId(), List.of()).stream()
                    .map(tagMap::get)
                    .filter(java.util.Objects::nonNull)
                    .toList();
            documents.add(ArticleDocument.builder()
                    .id(article.getId())
                    .title(article.getTitle())
                    .slug(article.getSlug())
                    .summary(article.getSummary())
                    .content(article.getContentPlain())
                    .categoryId(article.getCategoryId())
                    .categoryName(category == null ? null : category.getName())
                    .categorySlug(category == null ? null : category.getSlug())
                    .tagIds(tags.stream().map(Tag::getId).toList())
                    .tags(tags.stream().map(Tag::getName).toList())
                    .tagSlugs(tags.stream().map(Tag::getSlug).toList())
                    .publishedAt(article.getPublishedAt() == null
                            ? null
                            : article.getPublishedAt().toEpochSecond(ZoneOffset.UTC))
                    .views(article.getViews())
                    .status(article.getStatus())
                    .build());
        }
        return documents;
    }
}
