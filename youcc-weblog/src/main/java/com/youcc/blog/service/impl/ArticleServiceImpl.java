package com.youcc.blog.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.youcc.blog.common.PageResult;
import com.youcc.blog.common.constant.ArticleConstants;
import com.youcc.blog.dto.request.ArticleDraftRequestDto;
import com.youcc.blog.dto.request.ArticleSaveRequestDto;
import com.youcc.blog.dto.response.ArticleAdminCardDto;
import com.youcc.blog.dto.response.ArticleAdminDetailDto;
import com.youcc.blog.dto.response.ArticleCardDto;
import com.youcc.blog.dto.response.ArticleDetailDto;
import com.youcc.blog.dto.response.ArticleNeighborDto;
import com.youcc.blog.dto.response.CategoryBriefDto;
import com.youcc.blog.dto.response.DraftSavedDto;
import com.youcc.blog.dto.response.RelatedArticleDto;
import com.youcc.blog.dto.response.SlugAvailableDto;
import com.youcc.blog.dto.response.TagBriefDto;
import com.youcc.blog.entity.Article;
import com.youcc.blog.entity.ArticleTag;
import com.youcc.blog.entity.Category;
import com.youcc.blog.entity.Tag;
import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.event.ArticleChangedEvent;
import com.youcc.blog.exception.BizException;
import com.youcc.blog.mapper.ArticleMapper;
import com.youcc.blog.mapper.ArticleTagMapper;
import com.youcc.blog.mapper.CategoryMapper;
import com.youcc.blog.mapper.TagMapper;
import com.youcc.blog.service.ArticleService;
import com.youcc.blog.util.MarkdownUtils;
import com.youcc.blog.util.SlugUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 文章服务实现。
 * <p>
 * 说明：缓存（C-01 等）与搜索索引同步（ArticleChangedEvent）在 M4/M5 接入，
 * 本阶段写操作只负责数据库与关联表的一致性。
 */
@Slf4j
@Service
public class ArticleServiceImpl implements ArticleService {

    /** 文章 Mapper */
    @Resource
    private ArticleMapper articleMapper;

    /** 文章-标签关联 Mapper */
    @Resource
    private ArticleTagMapper articleTagMapper;

    /** 分类 Mapper（校验分类存在、组装分类简要信息） */
    @Resource
    private CategoryMapper categoryMapper;

    /** 标签 Mapper（校验标签存在、组装标签简要信息） */
    @Resource
    private TagMapper tagMapper;

    /** 事件发布器：写操作事务内发布 ArticleChangedEvent，M4/M5 监听者做索引同步与缓存失效 */
    @Resource
    private ApplicationEventPublisher eventPublisher;

    // ==================== 管理端 ====================

    /**
     * 管理端文章分页列表（含草稿）：按更新时间倒序。
     */
    @Override
    public PageResult<ArticleAdminCardDto> listAdmin(int page, int size, Integer status, String keyword) {
        LambdaQueryWrapper<Article> queryWrapper = Wrappers.<Article>lambdaQuery();
        // 状态筛选：null 表示全部
        queryWrapper.eq(status != null, Article::getStatus, status);
        // 关键词筛选：标题或 slug 模糊匹配
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            queryWrapper.and(w -> w.like(Article::getTitle, kw).or().like(Article::getSlug, kw));
        }
        queryWrapper.orderByDesc(Article::getUpdatedAt).orderByDesc(Article::getId);
        Page<Article> result = articleMapper.selectPage(new Page<>(page, size), queryWrapper);

        // 管理端卡片在基础卡片上附加 status/deleted
        List<ArticleAdminCardDto> records = buildCards(result.getRecords(),
                (article, category, tags) -> ArticleAdminCardDto.builder()
                        .id(article.getId())
                        .title(article.getTitle())
                        .slug(article.getSlug())
                        .summary(article.getSummary())
                        .cover(article.getCover())
                        .category(category)
                        .tags(tags)
                        .views(article.getViews())
                        .readingTime(article.getReadingTime())
                        .isTop(article.getIsTop())
                        .isFeatured(article.getIsFeatured())
                        .publishedAt(article.getPublishedAt())
                        .status(article.getStatus())
                        .deleted(Boolean.TRUE.equals(article.getDeleted()))
                        .build());
        return PageResult.of(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 管理端编辑详情：包含 Markdown 源码与标签 ID 列表。
     */
    @Override
    public ArticleAdminDetailDto getAdminDetail(Long id) {
        Article article = getArticleOrThrow(id);
        // 分类简要信息
        CategoryBriefDto category = article.getCategoryId() == null
                ? null
                : findCategoryBrief(article.getCategoryId());
        // 标签简要信息与 ID 列表
        List<TagBriefDto> tags = findTagsByArticleId(article.getId());
        List<Long> tagIds = tags.stream().map(TagBriefDto::getId).toList();
        return toAdminDetail(article, category, tagIds, tags);
    }

    /**
     * 新建文章。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ArticleAdminDetailDto create(ArticleSaveRequestDto articleSaveRequestDto) {
        // 校验分类/标签引用
        validateCategory(articleSaveRequestDto.getCategoryId());
        Set<Long> tagIds = normalizeTagIds(articleSaveRequestDto.getTagIds());
        validateTags(tagIds);

        // 处理 slug：手填须唯一，为空则标题转拼音并自动避让冲突
        String slug = resolveSlugForCreate(articleSaveRequestDto.getSlug(), articleSaveRequestDto.getTitle());

        // 渲染管线：HTML + 纯文本 + 阅读时长
        MarkdownUtils.Processed processed = MarkdownUtils.process(articleSaveRequestDto.getContentMd());
        // 摘要为空时取纯文本前 120 字
        String summary = resolveSummary(articleSaveRequestDto.getSummary(), processed.plain());

        LocalDateTime now = LocalDateTime.now();
        int status = articleSaveRequestDto.getStatus() == null
                ? ArticleConstants.STATUS_DRAFT
                : articleSaveRequestDto.getStatus();

        Article article = Article.builder()
                .title(articleSaveRequestDto.getTitle())
                .slug(slug)
                .summary(summary)
                .contentMd(articleSaveRequestDto.getContentMd())
                .contentHtml(processed.html())
                .contentPlain(processed.plain())
                .cover(articleSaveRequestDto.getCover())
                .categoryId(articleSaveRequestDto.getCategoryId())
                .status(status)
                .isTop(Boolean.TRUE.equals(articleSaveRequestDto.getIsTop()))
                .isFeatured(Boolean.TRUE.equals(articleSaveRequestDto.getIsFeatured()))
                .allowComment(articleSaveRequestDto.getAllowComment() == null
                        ? Boolean.TRUE
                        : articleSaveRequestDto.getAllowComment())
                .views(0L)
                .readingTime(processed.readingTime())
                // 发布时补 publishedAt，草稿为空
                .publishedAt(status == ArticleConstants.STATUS_PUBLISHED ? now : null)
                .deleted(false)
                .createdAt(now)
                .updatedAt(now)
                .build();
        articleMapper.insert(article);

        // 写入文章-标签关联
        saveArticleTags(article.getId(), tagIds);
        log.info("新建文章 id={} slug={} status={}", article.getId(), article.getSlug(), status);
        // 发布事件：M4/M5 监听者在事务提交后同步索引、失效缓存
        eventPublisher.publishEvent(new ArticleChangedEvent(
                article.getId(), article.getSlug(), null, ArticleChangedEvent.Action.CREATED));

        return getAdminDetail(article.getId());
    }

    /**
     * 更新文章（全量覆盖）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ArticleAdminDetailDto update(Long id, ArticleSaveRequestDto articleSaveRequestDto) {
        Article existing = getArticleOrThrow(id);
        // 校验分类/标签引用
        validateCategory(articleSaveRequestDto.getCategoryId());
        Set<Long> tagIds = normalizeTagIds(articleSaveRequestDto.getTagIds());
        validateTags(tagIds);

        // slug：手填则校验格式并排除自身判重；为空则保留原 slug
        String slug = resolveSlugForUpdate(articleSaveRequestDto.getSlug(), existing);

        // 重新渲染 Markdown 管线
        MarkdownUtils.Processed processed = MarkdownUtils.process(articleSaveRequestDto.getContentMd());
        String summary = resolveSummary(articleSaveRequestDto.getSummary(), processed.plain());

        LocalDateTime now = LocalDateTime.now();
        int status = articleSaveRequestDto.getStatus() == null
                ? existing.getStatus()
                : articleSaveRequestDto.getStatus();
        // 发布时间：首次发布补当前时间，已有则保持不变
        LocalDateTime publishedAt = existing.getPublishedAt();
        if (status == ArticleConstants.STATUS_PUBLISHED && publishedAt == null) {
            publishedAt = now;
        }

        // 使用 UpdateWrapper 显式 set 可空字段，避免 MyBatis-Plus 默认忽略 null 导致无法清空
        articleMapper.update(null, Wrappers.<Article>lambdaUpdate()
                .eq(Article::getId, id)
                .set(Article::getTitle, articleSaveRequestDto.getTitle())
                .set(Article::getSlug, slug)
                .set(Article::getSummary, summary)
                .set(Article::getContentMd, articleSaveRequestDto.getContentMd())
                .set(Article::getContentHtml, processed.html())
                .set(Article::getContentPlain, processed.plain())
                .set(Article::getCover, articleSaveRequestDto.getCover())
                .set(Article::getCategoryId, articleSaveRequestDto.getCategoryId())
                .set(Article::getStatus, status)
                .set(Article::getIsTop, Boolean.TRUE.equals(articleSaveRequestDto.getIsTop()))
                .set(Article::getIsFeatured, Boolean.TRUE.equals(articleSaveRequestDto.getIsFeatured()))
                .set(Article::getAllowComment, articleSaveRequestDto.getAllowComment() == null
                        ? Boolean.TRUE
                        : articleSaveRequestDto.getAllowComment())
                .set(Article::getReadingTime, processed.readingTime())
                .set(Article::getPublishedAt, publishedAt)
                .set(Article::getUpdatedAt, now));

        // 关联标签全量覆盖：先删后插
        articleTagMapper.delete(Wrappers.<ArticleTag>lambdaQuery().eq(ArticleTag::getArticleId, id));
        saveArticleTags(id, tagIds);
        log.info("更新文章 id={} slug={} status={}", id, slug, status);
        // 发布事件：slug 变化时带上旧值，供索引同步删除旧文档
        String oldSlug = existing.getSlug().equals(slug) ? null : existing.getSlug();
        eventPublisher.publishEvent(new ArticleChangedEvent(
                id, slug, oldSlug, ArticleChangedEvent.Action.UPDATED));

        return getAdminDetail(id);
    }

    /**
     * 草稿自动保存：只更新轻量字段，不渲染 HTML、不校验 slug、不触发索引。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public DraftSavedDto saveDraft(Long id, ArticleDraftRequestDto articleDraftRequestDto) {
        // 文章必须存在
        getArticleOrThrow(id);
        // 分类存在性校验（传了才校验）
        validateCategory(articleDraftRequestDto.getCategoryId());
        // 标签校验（传了才校验，null 表示不改动关联）
        Set<Long> tagIds = null;
        if (articleDraftRequestDto.getTagIds() != null) {
            tagIds = normalizeTagIds(articleDraftRequestDto.getTagIds());
            validateTags(tagIds);
        }

        LocalDateTime now = LocalDateTime.now();
        // 只 set 请求中非 null 的字段
        articleMapper.update(null, Wrappers.<Article>lambdaUpdate()
                .eq(Article::getId, id)
                .set(articleDraftRequestDto.getTitle() != null, Article::getTitle, articleDraftRequestDto.getTitle())
                .set(articleDraftRequestDto.getContentMd() != null, Article::getContentMd, articleDraftRequestDto.getContentMd())
                .set(articleDraftRequestDto.getSummary() != null, Article::getSummary, articleDraftRequestDto.getSummary())
                .set(articleDraftRequestDto.getCover() != null, Article::getCover, articleDraftRequestDto.getCover())
                .set(articleDraftRequestDto.getCategoryId() != null, Article::getCategoryId, articleDraftRequestDto.getCategoryId())
                .set(Article::getUpdatedAt, now));

        // 只有显式传入 tagIds 时才覆盖关联
        if (tagIds != null) {
            articleTagMapper.delete(Wrappers.<ArticleTag>lambdaQuery().eq(ArticleTag::getArticleId, id));
            saveArticleTags(id, tagIds);
        }
        log.debug("草稿自动保存 id={}", id);
        return DraftSavedDto.builder().savedAt(now).build();
    }

    /**
     * 发布：转为已发布；publishedAt 为空时写当前时间。
     */
    @Override
    public void publish(Long id) {
        Article existing = getArticleOrThrow(id);
        LocalDateTime now = LocalDateTime.now();
        articleMapper.update(null, Wrappers.<Article>lambdaUpdate()
                .eq(Article::getId, id)
                .set(Article::getStatus, ArticleConstants.STATUS_PUBLISHED)
                .set(Article::getPublishedAt, existing.getPublishedAt() == null ? now : existing.getPublishedAt())
                .set(Article::getUpdatedAt, now));
        log.info("发布文章 id={} slug={}", id, existing.getSlug());
        eventPublisher.publishEvent(new ArticleChangedEvent(
                id, existing.getSlug(), null, ArticleChangedEvent.Action.PUBLISHED));
    }

    /**
     * 撤回：转为草稿（保留 publishedAt，再次发布时沿用原发布时间）。
     */
    @Override
    public void unpublish(Long id) {
        Article existing = getArticleOrThrow(id);
        articleMapper.update(null, Wrappers.<Article>lambdaUpdate()
                .eq(Article::getId, id)
                .set(Article::getStatus, ArticleConstants.STATUS_DRAFT)
                .set(Article::getUpdatedAt, LocalDateTime.now()));
        log.info("撤回文章 id={} slug={}", id, existing.getSlug());
        eventPublisher.publishEvent(new ArticleChangedEvent(
                id, existing.getSlug(), null, ArticleChangedEvent.Action.UNPUBLISHED));
    }

    /**
     * 修改置顶状态。
     */
    @Override
    public void updateTop(Long id, Boolean isTop) {
        Article existing = getArticleOrThrow(id);
        articleMapper.update(null, Wrappers.<Article>lambdaUpdate()
                .eq(Article::getId, id)
                .set(Article::getIsTop, Boolean.TRUE.equals(isTop))
                .set(Article::getUpdatedAt, LocalDateTime.now()));
        log.info("修改置顶 id={} isTop={}", id, isTop);
        eventPublisher.publishEvent(new ArticleChangedEvent(
                id, existing.getSlug(), null, ArticleChangedEvent.Action.TOP_CHANGED));
    }

    /**
     * 逻辑删除文章，并清理标签关联。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Article existing = getArticleOrThrow(id);
        // 逻辑删除（@TableLogic 自动改写为 UPDATE deleted = 1）
        articleMapper.deleteById(id);
        // 清理关联，避免标签统计把已删除文章算进去
        articleTagMapper.delete(Wrappers.<ArticleTag>lambdaQuery().eq(ArticleTag::getArticleId, id));
        log.info("删除文章 id={} slug={}", id, existing.getSlug());
        eventPublisher.publishEvent(new ArticleChangedEvent(
                id, existing.getSlug(), null, ArticleChangedEvent.Action.DELETED));
    }

    /**
     * slug 可用性检查；suggest=true 且冲突时返回建议值（base-2、base-3…）。
     */
    @Override
    public SlugAvailableDto checkSlugAvailable(String slug, boolean suggest) {
        if (slug == null || !SlugUtils.isValid(slug)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "文章别名仅支持小写字母、数字和 -，长度 1-200");
        }
        boolean occupied = articleMapper.countBySlug(slug, null) > 0;
        if (!occupied) {
            return SlugAvailableDto.builder().available(true).build();
        }
        String suggested = null;
        if (suggest) {
            suggested = findAvailableSlug(slug);
        }
        return SlugAvailableDto.builder().available(false).suggested(suggested).build();
    }

    // ==================== 公开 ====================

    /**
     * 公开文章分页列表：仅已发布，按置顶 + 发布时间倒序或浏览量倒序。
     */
    @Override
    public PageResult<ArticleCardDto> listPublic(int page, int size, Long categoryId, Long tagId, String sort) {
        LambdaQueryWrapper<Article> queryWrapper = Wrappers.<Article>lambdaQuery()
                .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED);
        queryWrapper.eq(categoryId != null, Article::getCategoryId, categoryId);
        // 按标签筛选：先查关联表拿到文章 ID 集合，再作为 in 条件
        if (tagId != null) {
            List<Long> articleIds = articleTagMapper.selectList(
                            Wrappers.<ArticleTag>lambdaQuery().eq(ArticleTag::getTagId, tagId))
                    .stream().map(ArticleTag::getArticleId).toList();
            if (articleIds.isEmpty()) {
                return PageResult.of(List.of(), 0, page, size);
            }
            queryWrapper.in(Article::getId, articleIds);
        }
        if ("hot".equals(sort)) {
            queryWrapper.orderByDesc(Article::getViews).orderByDesc(Article::getPublishedAt);
        } else {
            // latest：置顶优先，其次发布时间倒序
            queryWrapper.orderByDesc(Article::getIsTop).orderByDesc(Article::getPublishedAt);
        }
        Page<Article> result = articleMapper.selectPage(new Page<>(page, size), queryWrapper);
        // 公开卡片：不含 status/deleted
        List<ArticleCardDto> records = buildCards(result.getRecords(),
                (article, category, tags) -> ArticleCardDto.builder()
                        .id(article.getId())
                        .title(article.getTitle())
                        .slug(article.getSlug())
                        .summary(article.getSummary())
                        .cover(article.getCover())
                        .category(category)
                        .tags(tags)
                        .views(article.getViews())
                        .readingTime(article.getReadingTime())
                        .isTop(article.getIsTop())
                        .isFeatured(article.getIsFeatured())
                        .publishedAt(article.getPublishedAt())
                        .build());
        return PageResult.of(records, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 公开文章详情：按 slug 查已发布文章，组装前后篇与相关文章。
     */
    @Override
    public ArticleDetailDto getPublicDetail(String slug) {
        Article article = articleMapper.selectOne(
                Wrappers.<Article>lambdaQuery()
                        .eq(Article::getSlug, slug)
                        .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED));
        if (article == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在或未发布");
        }

        // 分类与标签
        CategoryBriefDto category = article.getCategoryId() == null ? null : findCategoryBrief(article.getCategoryId());
        List<TagBriefDto> tags = findTagsByArticleId(article.getId());

        ArticleDetailDto detail = ArticleDetailDto.builder()
                .id(article.getId())
                .title(article.getTitle())
                .slug(article.getSlug())
                .summary(article.getSummary())
                .cover(article.getCover())
                .category(category)
                .tags(tags)
                .views(article.getViews())
                .readingTime(article.getReadingTime())
                .isTop(article.getIsTop())
                .isFeatured(article.getIsFeatured())
                .publishedAt(article.getPublishedAt())
                .contentHtml(article.getContentHtml())
                .allowComment(article.getAllowComment())
                .prev(findNeighbor(article, true))
                .next(findNeighbor(article, false))
                .related(findRelated(article.getId(), tags))
                .build();
        return detail;
    }

    /**
     * 相关文章（API.md 5.3）：当前降级为同标签按浏览量降序；M4 接入 Meilisearch 相似检索。
     */
    @Override
    public List<RelatedArticleDto> listRelated(String slug, int limit) {
        Article article = articleMapper.selectOne(
                Wrappers.<Article>lambdaQuery()
                        .eq(Article::getSlug, slug)
                        .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED));
        if (article == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在或未发布");
        }
        List<Long> tagIds = articleTagMapper.selectList(
                        Wrappers.<ArticleTag>lambdaQuery().eq(ArticleTag::getArticleId, article.getId()))
                .stream().map(ArticleTag::getTagId).toList();
        if (tagIds.isEmpty()) {
            return List.of();
        }
        // 同标签的其他文章 ID
        List<Long> relatedIds = articleTagMapper.selectList(
                        Wrappers.<ArticleTag>lambdaQuery()
                                .in(ArticleTag::getTagId, tagIds)
                                .ne(ArticleTag::getArticleId, article.getId()))
                .stream().map(ArticleTag::getArticleId).distinct().toList();
        if (relatedIds.isEmpty()) {
            return List.of();
        }
        return articleMapper.selectList(Wrappers.<Article>lambdaQuery()
                        .in(Article::getId, relatedIds)
                        .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED)
                        .orderByDesc(Article::getViews)
                        .last("LIMIT " + limit))
                .stream()
                .map(a -> RelatedArticleDto.builder()
                        .slug(a.getSlug())
                        .title(a.getTitle())
                        .cover(a.getCover())
                        .publishedAt(a.getPublishedAt())
                        .build())
                .toList();
    }

    // ==================== 内部工具 ====================

    /**
     * 查询文章，不存在（或已逻辑删除）抛 40401。
     */
    private Article getArticleOrThrow(Long id) {
        Article article = articleMapper.selectById(id);
        if (article == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "文章不存在");
        }
        return article;
    }

    /**
     * 校验分类是否存在（categoryId 非空时）。
     */
    private void validateCategory(Long categoryId) {
        if (categoryId == null) {
            return;
        }
        if (categoryMapper.selectById(categoryId) == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "分类不存在");
        }
    }

    /**
     * 去重并去掉 null 的标签 ID 集合（保留顺序）。
     */
    private Set<Long> normalizeTagIds(List<Long> tagIds) {
        Set<Long> result = new LinkedHashSet<>();
        if (tagIds != null) {
            for (Long tagId : tagIds) {
                if (tagId != null) {
                    result.add(tagId);
                }
            }
        }
        return result;
    }

    /**
     * 校验标签 ID 是否全部存在。
     */
    private void validateTags(Set<Long> tagIds) {
        if (tagIds.isEmpty()) {
            return;
        }
        Long count = tagMapper.selectCount(Wrappers.<Tag>lambdaQuery().in(Tag::getId, tagIds));
        if (count == null || count != tagIds.size()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "标签不存在");
        }
    }

    /**
     * 解析新建时的 slug：手填则校验唯一；为空则标题转拼音并自动避让冲突。
     */
    private String resolveSlugForCreate(String rawSlug, String title) {
        if (rawSlug != null && !rawSlug.isBlank()) {
            // 手填：格式校验（@Pattern 已做，这里兜底）并判重
            if (!SlugUtils.isValid(rawSlug)) {
                throw new BizException(ErrorCode.PARAM_INVALID, "文章别名仅支持小写字母、数字和 -，长度 1-200");
            }
            if (articleMapper.countBySlug(rawSlug, null) > 0) {
                throw new BizException(ErrorCode.CONFLICT, "文章别名已存在");
            }
            return rawSlug;
        }
        // 自动生成：标题转拼音，冲突时追加 -2、-3…
        String base = SlugUtils.fromTitle(title);
        return findAvailableSlug(base);
    }

    /**
     * 解析更新时的 slug：手填则校验唯一（排除自身）；为空则保留原 slug。
     */
    private String resolveSlugForUpdate(String rawSlug, Article existing) {
        if (rawSlug == null || rawSlug.isBlank()) {
            return existing.getSlug();
        }
        if (!SlugUtils.isValid(rawSlug)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "文章别名仅支持小写字母、数字和 -，长度 1-200");
        }
        // 排除自身判重
        if (articleMapper.countBySlug(rawSlug, existing.getId()) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "文章别名已存在");
        }
        return rawSlug;
    }

    /**
     * 在 base 基础上找到第一个可用的 slug（base、base-2、base-3…）。
     */
    private String findAvailableSlug(String base) {
        String candidate = base;
        int seq = 1;
        while (articleMapper.countBySlug(candidate, null) > 0) {
            seq++;
            candidate = SlugUtils.withSuffix(base, seq);
        }
        return candidate;
    }

    /**
     * 摘要为空时用纯文本前 120 字回退。
     */
    private String resolveSummary(String rawSummary, String plain) {
        if (rawSummary != null && !rawSummary.isBlank()) {
            return rawSummary;
        }
        return MarkdownUtils.fallbackSummary(plain);
    }

    /**
     * 写入文章-标签关联。
     */
    private void saveArticleTags(Long articleId, Set<Long> tagIds) {
        for (Long tagId : tagIds) {
            articleTagMapper.insert(ArticleTag.of(articleId, tagId));
        }
    }

    /**
     * 查询文章所属分类简要信息；分类已被删除时返回 null。
     */
    private CategoryBriefDto findCategoryBrief(Long categoryId) {
        Category category = categoryMapper.selectById(categoryId);
        if (category == null) {
            return null;
        }
        return CategoryBriefDto.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .build();
    }

    /**
     * 查询文章关联的标签简要信息列表（按标签 id 升序）。
     */
    private List<TagBriefDto> findTagsByArticleId(Long articleId) {
        List<Long> tagIds = articleTagMapper.selectList(
                        Wrappers.<ArticleTag>lambdaQuery().eq(ArticleTag::getArticleId, articleId))
                .stream().map(ArticleTag::getTagId).toList();
        if (tagIds.isEmpty()) {
            return List.of();
        }
        return tagMapper.selectList(Wrappers.<Tag>lambdaQuery()
                        .in(Tag::getId, tagIds)
                        .orderByAsc(Tag::getId))
                .stream()
                .map(tag -> TagBriefDto.builder()
                        .id(tag.getId())
                        .name(tag.getName())
                        .slug(tag.getSlug())
                        .build())
                .toList();
    }

    /**
     * 批量把文章实体转换为卡片 DTO，批量查分类与标签避免 N+1。
     *
     * @param articles 文章实体列表
     * @param factory  卡片工厂：根据文章实体、分类简要信息、标签简要信息构造目标卡片
     */
    private <T extends ArticleCardDto> List<T> buildCards(List<Article> articles,
                                                          CardFactory<T> factory) {
        if (articles.isEmpty()) {
            return List.of();
        }
        List<Long> articleIds = articles.stream().map(Article::getId).toList();

        // 批量查分类
        Set<Long> categoryIds = new LinkedHashSet<>();
        for (Article article : articles) {
            if (article.getCategoryId() != null) {
                categoryIds.add(article.getCategoryId());
            }
        }
        Map<Long, CategoryBriefDto> categoryMap = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            for (Category category : categoryMapper.selectBatchIds(categoryIds)) {
                categoryMap.put(category.getId(), CategoryBriefDto.builder()
                        .id(category.getId())
                        .name(category.getName())
                        .slug(category.getSlug())
                        .build());
            }
        }

        // 批量查文章-标签关联
        List<ArticleTag> links = articleTagMapper.selectList(
                Wrappers.<ArticleTag>lambdaQuery().in(ArticleTag::getArticleId, articleIds));
        Map<Long, List<Long>> tagIdMap = new HashMap<>();
        for (ArticleTag link : links) {
            tagIdMap.computeIfAbsent(link.getArticleId(), k -> new ArrayList<>()).add(link.getTagId());
        }
        // 批量查标签
        Set<Long> allTagIds = new LinkedHashSet<>();
        for (List<Long> ids : tagIdMap.values()) {
            allTagIds.addAll(ids);
        }
        Map<Long, TagBriefDto> tagMap = new HashMap<>();
        if (!allTagIds.isEmpty()) {
            for (Tag tag : tagMapper.selectBatchIds(allTagIds)) {
                tagMap.put(tag.getId(), TagBriefDto.builder()
                        .id(tag.getId())
                        .name(tag.getName())
                        .slug(tag.getSlug())
                        .build());
            }
        }

        List<T> cards = new ArrayList<>(articles.size());
        for (Article article : articles) {
            // 该文章的标签简要信息（按 id 升序，保持稳定）
            List<TagBriefDto> articleTags = tagIdMap.getOrDefault(article.getId(), List.of()).stream()
                    .map(tagMap::get)
                    .filter(Objects::nonNull)
                    .sorted(Comparator.comparing(TagBriefDto::getId))
                    .toList();
            CategoryBriefDto category = article.getCategoryId() == null
                    ? null
                    : categoryMap.get(article.getCategoryId());
            cards.add(factory.create(article, category, articleTags));
        }
        return cards;
    }

    /**
     * 卡片工厂：由文章实体及其分类/标签简要信息构造指定类型的卡片 DTO。
     */
    @FunctionalInterface
    private interface CardFactory<T extends ArticleCardDto> {
        T create(Article article, CategoryBriefDto category, List<TagBriefDto> tags);
    }

    /**
     * 查找上一篇/下一篇（按 publishedAt 相邻的已发布文章）。
     *
     * @param prev true 找上一篇（更早发布），false 找下一篇（更晚发布）
     */
    private ArticleNeighborDto findNeighbor(Article current, boolean prev) {
        LocalDateTime publishedAt = current.getPublishedAt();
        if (publishedAt == null) {
            return null;
        }
        LambdaQueryWrapper<Article> queryWrapper = Wrappers.<Article>lambdaQuery()
                .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED)
                .ne(Article::getId, current.getId());
        if (prev) {
            queryWrapper.lt(Article::getPublishedAt, publishedAt)
                    .orderByDesc(Article::getPublishedAt)
                    .last("LIMIT 1");
        } else {
            queryWrapper.gt(Article::getPublishedAt, publishedAt)
                    .orderByAsc(Article::getPublishedAt)
                    .last("LIMIT 1");
        }
        Article neighbor = articleMapper.selectOne(queryWrapper);
        if (neighbor == null) {
            return null;
        }
        return ArticleNeighborDto.builder()
                .slug(neighbor.getSlug())
                .title(neighbor.getTitle())
                .build();
    }

    /**
     * 相关文章（降级路径）：同标签已发布文章按浏览量降序，最多 5 篇。
     * 接入 Meilisearch 后改为相似检索（M4）。
     */
    private List<ArticleNeighborDto> findRelated(Long articleId, List<TagBriefDto> tags) {
        if (tags.isEmpty()) {
            return List.of();
        }
        List<Long> tagIds = tags.stream().map(TagBriefDto::getId).toList();
        // 通过标签找到其他文章 ID
        List<Long> relatedIds = articleTagMapper.selectList(
                        Wrappers.<ArticleTag>lambdaQuery()
                                .in(ArticleTag::getTagId, tagIds)
                                .ne(ArticleTag::getArticleId, articleId))
                .stream().map(ArticleTag::getArticleId).distinct().toList();
        if (relatedIds.isEmpty()) {
            return List.of();
        }
        return articleMapper.selectList(Wrappers.<Article>lambdaQuery()
                        .in(Article::getId, relatedIds)
                        .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED)
                        .orderByDesc(Article::getViews)
                        .last("LIMIT 5"))
                .stream()
                .map(article -> ArticleNeighborDto.builder()
                        .slug(article.getSlug())
                        .title(article.getTitle())
                        .build())
                .toList();
    }

    /**
     * 实体转管理端详情 DTO。
     */
    private ArticleAdminDetailDto toAdminDetail(Article article, CategoryBriefDto category,
                                                List<Long> tagIds, List<TagBriefDto> tags) {
        return ArticleAdminDetailDto.builder()
                .id(article.getId())
                .title(article.getTitle())
                .slug(article.getSlug())
                .summary(article.getSummary())
                .contentMd(article.getContentMd())
                .contentHtml(article.getContentHtml())
                .cover(article.getCover())
                .categoryId(article.getCategoryId())
                .category(category)
                .tagIds(tagIds)
                .tags(tags)
                .status(article.getStatus())
                .allowComment(article.getAllowComment())
                .isTop(article.getIsTop())
                .isFeatured(article.getIsFeatured())
                .views(article.getViews())
                .readingTime(article.getReadingTime())
                .publishedAt(article.getPublishedAt())
                .createdAt(article.getCreatedAt())
                .updatedAt(article.getUpdatedAt())
                .build();
    }
}
