package com.youcc.blog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.youcc.blog.common.JsonUtils;
import com.youcc.blog.common.constant.RedisKeyConstants;
import com.youcc.blog.dto.response.CategoryBriefDto;
import com.youcc.blog.dto.response.HotKeywordDto;
import com.youcc.blog.dto.response.SearchRecordDto;
import com.youcc.blog.dto.response.SearchResultDto;
import com.youcc.blog.dto.response.SearchSuggestDto;
import com.youcc.blog.dto.response.TagBriefDto;
import com.youcc.blog.entity.Article;
import com.youcc.blog.entity.ArticleTag;
import com.youcc.blog.entity.Category;
import com.youcc.blog.entity.Tag;
import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.exception.BizException;
import com.youcc.blog.mapper.ArticleMapper;
import com.youcc.blog.mapper.ArticleSearchMapper;
import com.youcc.blog.mapper.ArticleTagMapper;
import com.youcc.blog.mapper.CategoryMapper;
import com.youcc.blog.mapper.TagMapper;
import com.youcc.blog.search.MeiliSearchClient;
import com.youcc.blog.search.SearchAvailability;
import com.youcc.blog.service.SearchService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 搜索服务实现：优先 Meilisearch，不可用时降级 MySQL FULLTEXT（API.md 第 6 章）。
 */
@Slf4j
@Service
public class SearchServiceImpl implements SearchService {

    /** 热词 ZSET 键日期格式 */
    private static final DateTimeFormatter HOT_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 热词跨天求和的最大天数 */
    private static final int MAX_HOT_DAYS = 8;

    /** 联想结果缓存时长（秒） */
    private static final long SUGGEST_CACHE_SECONDS = 300L;

    @Resource
    private SearchAvailability searchAvailability;

    @Resource
    private MeiliSearchClient meiliSearchClient;

    @Resource
    private ArticleSearchMapper articleSearchMapper;

    @Resource
    private ArticleMapper articleMapper;

    @Resource
    private ArticleTagMapper articleTagMapper;

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private TagMapper tagMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private JsonUtils jsonUtils;

    @Override
    public SearchResultDto search(String keyword, String category, String tag, Integer year,
                                  String sort, int page, int size) {
        // 关键词必填，1-64 字符
        if (keyword == null || keyword.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "检索词不能为空");
        }
        String q = keyword.trim();
        if (q.length() > 64) {
            throw new BizException(ErrorCode.PARAM_INVALID, "检索词长度不能超过 64");
        }
        long start = System.currentTimeMillis();
        // 记录热词（尽量不阻塞主流程）
        recordKeyword(q);

        // 分类/标签/年份筛选
        Long categoryId = null;
        if (category != null && !category.isBlank()) {
            Category c = categoryMapper.selectOne(
                    Wrappers.<Category>lambdaQuery().eq(Category::getSlug, category));
            if (c == null) {
                return emptyResult(page, size, false, System.currentTimeMillis() - start);
            }
            categoryId = c.getId();
        }
        List<Long> articleIds = null;
        if (tag != null && !tag.isBlank()) {
            Tag t = tagMapper.selectOne(Wrappers.<Tag>lambdaQuery().eq(Tag::getSlug, tag));
            if (t == null) {
                return emptyResult(page, size, false, System.currentTimeMillis() - start);
            }
            articleIds = articleTagMapper.selectList(
                            Wrappers.<ArticleTag>lambdaQuery().eq(ArticleTag::getTagId, t.getId()))
                    .stream().map(ArticleTag::getArticleId).distinct().toList();
            if (articleIds.isEmpty()) {
                return emptyResult(page, size, false, System.currentTimeMillis() - start);
            }
        }
        LocalDateTime yearStart = null;
        LocalDateTime yearEnd = null;
        if (year != null) {
            yearStart = LocalDateTime.of(year, 1, 1, 0, 0, 0);
            yearEnd = yearStart.plusYears(1);
        }

        // 优先走 Meilisearch
        if (searchAvailability.isAvailable()) {
            try {
                return searchByMeili(q, categoryId, articleIds, yearStart, yearEnd, sort, page, size, start);
            } catch (Exception e) {
                // Meilisearch 查询失败 → 降级 MySQL
                log.warn("Meilisearch 查询失败，降级 MySQL FULLTEXT: {}", e.toString());
            }
        }
        // 降级：MySQL FULLTEXT
        return searchByMysql(q, categoryId, articleIds, yearStart, yearEnd, sort, page, size, start);
    }

    /**
     * Meilisearch 检索。
     */
    private SearchResultDto searchByMeili(String q, Long categoryId, List<Long> articleIds,
                                          LocalDateTime yearStart, LocalDateTime yearEnd,
                                          String sort, int page, int size, long start) {
        // 组装过滤表达式
        List<String> filters = new ArrayList<>();
        filters.add("status = 1");
        if (categoryId != null) {
            filters.add("categoryId = " + categoryId);
        }
        if (articleIds != null && !articleIds.isEmpty()) {
            List<String> idExprs = articleIds.stream().map(id -> "id = " + id).toList();
            filters.add("(" + String.join(" OR ", idExprs) + ")");
        }
        if (yearStart != null && yearEnd != null) {
            long from = yearStart.toEpochSecond(ZoneOffset.UTC);
            long to = yearEnd.toEpochSecond(ZoneOffset.UTC);
            filters.add("publishedAt >= " + from + " AND publishedAt < " + to);
        }
        String filter = String.join(" AND ", filters);
        // 排序：latest / hot / relevance（默认）
        String meiliSort = null;
        if ("latest".equals(sort)) {
            meiliSort = "publishedAt:desc";
        } else if ("hot".equals(sort)) {
            meiliSort = "views:desc";
        }
        MeiliSearchClient.Hits hits = meiliSearchClient.search(q, filter, meiliSort, page, size);

        List<SearchRecordDto> records = new ArrayList<>();
        for (Map<String, Object> hit : hits.documents()) {
            Long id = toLong(hit.get("id"));
            if (id == null) {
                continue;
            }
            records.add(fromHit(hit, id));
        }
        long took = System.currentTimeMillis() - start;
        return SearchResultDto.builder()
                .records(records)
                .total(hits.estimatedTotal())
                .page(page)
                .size(size)
                .degraded(false)
                .tookMs(took)
                .build();
    }

    /**
     * 降级检索：MySQL FULLTEXT。
     */
    private SearchResultDto searchByMysql(String q, Long categoryId, List<Long> articleIds,
                                          LocalDateTime yearStart, LocalDateTime yearEnd,
                                          String sort, int page, int size, long start) {
        String booleanKeyword = toBooleanModeKeyword(q);
        int offset = (page - 1) * size;
        long total = articleSearchMapper.countFulltext(booleanKeyword, categoryId, articleIds, yearStart, yearEnd);
        List<Map<String, Object>> rows = total == 0
                ? List.of()
                : articleSearchMapper.searchFulltext(booleanKeyword, categoryId, articleIds,
                yearStart, yearEnd, sort, offset, size);
        List<Long> ids = rows.stream()
                .map(row -> toLong(row.get("id")))
                .filter(Objects::nonNull)
                .toList();
        List<SearchRecordDto> records = buildRecordsFromDb(ids, q);
        long took = System.currentTimeMillis() - start;
        return SearchResultDto.builder()
                .records(records)
                .total(total)
                .page(page)
                .size(size)
                .degraded(true)
                .tookMs(took)
                .build();
    }

    @Override
    public SearchSuggestDto suggest(String q) {
        if (q == null || q.trim().length() < 2) {
            return SearchSuggestDto.builder().titles(List.of()).tags(List.of()).build();
        }
        String keyword = q.trim();
        // 简短缓存：同一关键词 5 分钟内直接复用
        String cacheKey = RedisKeyConstants.buildKey("blog:suggest:", keyword.toLowerCase());        try {
            String cached = stringRedisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return parseSuggest(cached);
            }
        } catch (Exception e) {
            log.debug("读取联想缓存失败: {}", e.toString());
        }

        SearchSuggestDto result;
        if (searchAvailability.isAvailable()) {
            try {
                result = suggestByMeili(keyword);
            } catch (Exception e) {
                log.warn("Meilisearch 联想失败，降级 MySQL: {}", e.toString());
                result = suggestByMysql(keyword);
            }
        } else {
            result = suggestByMysql(keyword);
        }
        try {
            stringRedisTemplate.opsForValue().set(cacheKey, jsonUtils.toJson(result),
                    SUGGEST_CACHE_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.debug("写入联想缓存失败: {}", e.toString());
        }
        return result;
    }

    /**
     * Meilisearch 联想：标题与标签各搜一次，限制数量。
     */
    private SearchSuggestDto suggestByMeili(String q) {
        MeiliSearchClient.Hits titleHits = meiliSearchClient.search(q, "status = 1", null, 1, 5);
        List<SearchSuggestDto.TitleItem> titles = new ArrayList<>();
        for (Map<String, Object> hit : titleHits.documents()) {
            Object slug = hit.get("slug");
            Object title = hit.get("title");
            if (slug != null && title != null) {
                titles.add(SearchSuggestDto.TitleItem.builder()
                        .slug(slug.toString())
                        .title(title.toString())
                        .build());
            }
        }
        // 标签联想走 MySQL LIKE（量小，避免额外建索引）
        List<SearchSuggestDto.TagItem> tags = toTagItems(articleSearchMapper.suggestTags(q));
        return SearchSuggestDto.builder().titles(titles).tags(tags).build();
    }

    /**
     * 降级联想：MySQL LIKE。
     */
    private SearchSuggestDto suggestByMysql(String q) {
        List<SearchSuggestDto.TitleItem> titles = articleSearchMapper.suggestTitles(q).stream()
                .map(row -> SearchSuggestDto.TitleItem.builder()
                        .slug(String.valueOf(row.get("slug")))
                        .title(String.valueOf(row.get("title")))
                        .build())
                .toList();
        List<SearchSuggestDto.TagItem> tags = toTagItems(articleSearchMapper.suggestTags(q));
        return SearchSuggestDto.builder().titles(titles).tags(tags).build();
    }

    private List<SearchSuggestDto.TagItem> toTagItems(List<Map<String, Object>> rows) {
        return rows.stream()
                .map(row -> SearchSuggestDto.TagItem.builder()
                        .slug(String.valueOf(row.get("slug")))
                        .name(String.valueOf(row.get("name")))
                        .build())
                .toList();
    }

    @Override
    public List<HotKeywordDto> hotKeywords(int days, int limit) {
        int safeDays = Math.min(Math.max(days, 1), MAX_HOT_DAYS);
        int safeLimit = Math.min(Math.max(limit, 1), 50);
        Map<String, Long> totals = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        try {
            for (int i = 0; i < safeDays; i++) {
                String date = today.minusDays(i).format(HOT_DATE_FORMAT);
                String key = RedisKeyConstants.buildKey(RedisKeyConstants.SEARCH_HOT_PREFIX, date);
                Set<org.springframework.data.redis.core.ZSetOperations.TypedTuple<String>> tuples =
                        stringRedisTemplate.opsForZSet().reverseRangeWithScores(key, 0, safeLimit * 2L - 1);
                if (tuples == null) {
                    continue;
                }
                for (var tuple : tuples) {
                    if (tuple.getValue() == null) {
                        continue;
                    }
                    long score = tuple.getScore() == null ? 0L : tuple.getScore().longValue();
                    totals.merge(tuple.getValue(), score, Long::sum);
                }
            }
        } catch (Exception e) {
            log.warn("读取热词失败: {}", e.toString());
            return List.of();
        }
        return totals.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder()))
                .limit(safeLimit)
                .map(e -> HotKeywordDto.builder().keyword(e.getKey()).count(e.getValue()).build())
                .toList();
    }

    @Override
    public void recordKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }
        String key = RedisKeyConstants.buildKey(
                RedisKeyConstants.SEARCH_HOT_PREFIX, LocalDate.now().format(HOT_DATE_FORMAT));
        try {
            stringRedisTemplate.opsForZSet().incrementScore(key, keyword.trim().toLowerCase(), 1);
            // 热词键保留 9 天，超过跨天求和上限自动清理
            stringRedisTemplate.expire(key, 9, TimeUnit.DAYS);
        } catch (Exception e) {
            log.debug("记录热词失败: {}", e.toString());
        }
    }

    // ==================== 内部工具 ====================

    /**
     * 把命中文档转为搜索记录 DTO（字段来自 Meilisearch 文档，补充 tags）。
     */
    private SearchRecordDto fromHit(Map<String, Object> hit, Long id) {
        String snippet = hit.get("_formatted") instanceof Map<?, ?> formatted
                && formatted.get("content") != null
                ? String.valueOf(formatted.get("content"))
                : null;
        if (snippet == null && hit.get("content") != null) {
            snippet = String.valueOf(hit.get("content"));
        }
        // 分类/标签补充：文档已有 categoryName/categorySlug 与 tagSlugs，这里查库补齐 id 与名称
        CategoryBriefDto category = hit.get("categoryId") == null ? null : CategoryBriefDto.builder()
                .id(toLong(hit.get("categoryId")))
                .name(hit.get("categoryName") == null ? null : String.valueOf(hit.get("categoryName")))
                .slug(hit.get("categorySlug") == null ? null : String.valueOf(hit.get("categorySlug")))
                .build();
        List<TagBriefDto> tags = List.of();
        if (hit.get("tagIds") instanceof List<?> ids && !ids.isEmpty()) {
            List<Long> tagIdList = ids.stream().map(this::toLong).filter(Objects::nonNull).toList();
            if (!tagIdList.isEmpty()) {
                tags = tagMapper.selectBatchIds(tagIdList).stream()
                        .map(tag -> TagBriefDto.builder().id(tag.getId()).name(tag.getName()).slug(tag.getSlug()).build())
                        .toList();
            }
        }
        return SearchRecordDto.builder()
                .id(id)
                .title(String.valueOf(hit.getOrDefault("title", "")))
                .slug(String.valueOf(hit.getOrDefault("slug", "")))
                .summary(hit.get("summary") == null ? null : String.valueOf(hit.get("summary")))
                .snippet(snippet)
                .category(category)
                .tags(tags)
                .publishedAt(toLocalDateTime(hit.get("publishedAt")))
                .views(toLong(hit.get("views")))
                .build();
    }

    /**
     * 由文章 ID 列表构建搜索记录（MySQL 降级路径），生成简单命中片段。
     */
    private List<SearchRecordDto> buildRecordsFromDb(List<Long> ids, String keyword) {
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Article> articleMap = new HashMap<>();
        for (Article article : articleMapper.selectBatchIds(ids)) {
            articleMap.put(article.getId(), article);
        }
        // 标签关联批量查询
        Map<Long, List<TagBriefDto>> tagsMap = new HashMap<>();
        List<ArticleTag> links = articleTagMapper.selectList(
                Wrappers.<ArticleTag>lambdaQuery().in(ArticleTag::getArticleId, ids));
        if (!links.isEmpty()) {
            Set<Long> tagIds = links.stream().map(ArticleTag::getTagId).collect(java.util.stream.Collectors.toSet());
            Map<Long, TagBriefDto> tagBriefMap = new HashMap<>();
            for (Tag tag : tagMapper.selectBatchIds(tagIds)) {
                tagBriefMap.put(tag.getId(), TagBriefDto.builder()
                        .id(tag.getId()).name(tag.getName()).slug(tag.getSlug()).build());
            }
            for (ArticleTag link : links) {
                TagBriefDto brief = tagBriefMap.get(link.getTagId());
                if (brief != null) {
                    tagsMap.computeIfAbsent(link.getArticleId(), k -> new ArrayList<>()).add(brief);
                }
            }
        }
        // 分类批量查询
        Set<Long> categoryIds = articleMap.values().stream()
                .map(Article::getCategoryId).filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        Map<Long, CategoryBriefDto> categoryMap = new HashMap<>();
        if (!categoryIds.isEmpty()) {
            for (Category category : categoryMapper.selectBatchIds(categoryIds)) {
                categoryMap.put(category.getId(), CategoryBriefDto.builder()
                        .id(category.getId()).name(category.getName()).slug(category.getSlug()).build());
            }
        }

        List<SearchRecordDto> records = new ArrayList<>();
        for (Long id : ids) {
            Article article = articleMap.get(id);
            if (article == null) {
                continue;
            }
            records.add(SearchRecordDto.builder()
                    .id(article.getId())
                    .title(article.getTitle())
                    .slug(article.getSlug())
                    .summary(article.getSummary())
                    .snippet(buildSnippet(article.getContentPlain(), keyword))
                    .category(article.getCategoryId() == null ? null : categoryMap.get(article.getCategoryId()))
                    .tags(tagsMap.getOrDefault(id, List.of()))
                    .publishedAt(article.getPublishedAt())
                    .views(article.getViews())
                    .build());
        }
        return records;
    }

    /**
     * 降级路径的命中片段：转义 HTML 后把关键词包成 &lt;mark&gt;。
     */
    private String buildSnippet(String plain, String keyword) {
        if (plain == null || plain.isBlank()) {
            return "";
        }
        String escaped = escapeHtml(plain);
        String escapedKeyword = escapeHtml(keyword.trim());
        if (escapedKeyword.isEmpty()) {
            return escaped.length() > 160 ? escaped.substring(0, 160) : escaped;
        }
        String lower = escaped.toLowerCase();
        String lowerKeyword = escapedKeyword.toLowerCase();
        int index = lower.indexOf(lowerKeyword);
        int start = Math.max(0, index - 60);
        int end = Math.min(escaped.length(), (index < 0 ? 0 : index) + escapedKeyword.length() + 100);
        String window = escaped.substring(start, end);
        // 关键词高亮（大小写不敏感替换，使用转义后的关键词避免二次转义）
        String highlighted = window.replaceAll(
                "(?i)" + java.util.regex.Pattern.quote(escapedKeyword),
                java.util.regex.Matcher.quoteReplacement("<mark>" + escapedKeyword + "</mark>"));
        return (start > 0 ? "…" : "") + highlighted + (end < escaped.length() ? "…" : "");
    }

    private String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    /**
     * 把普通关键词转为 MySQL 布尔模式：每个词加 * 前缀匹配，用 AND 连接。
     */
    private String toBooleanModeKeyword(String q) {
        String[] terms = q.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String term : terms) {
            // 去掉布尔模式特殊字符，避免语法错误
            String cleaned = term.replaceAll("[+\\-<>()~*\"@]", "");
            if (cleaned.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append('+').append(cleaned).append('*');
        }
        // 全是特殊字符时退回脱敏后的原文
        return sb.isEmpty() ? q.replaceAll("[+\\-<>()~*\"@]", "") : sb.toString();
    }

    private SearchResultDto emptyResult(int page, int size, boolean degraded, long took) {
        return SearchResultDto.builder()
                .records(List.of())
                .total(0L)
                .page(page)
                .size(size)
                .degraded(degraded)
                .tookMs(took)
                .build();
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return Long.parseLong(s);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private LocalDateTime toLocalDateTime(Object value) {
        Long epoch = toLong(value);
        return epoch == null ? null
                : LocalDateTime.ofEpochSecond(epoch, 0, ZoneOffset.UTC);
    }

    /** 解析联想缓存 JSON */
    private SearchSuggestDto parseSuggest(String json) {
        try {
            return jsonUtils.fromJson(json, SearchSuggestDto.class);
        } catch (Exception e) {
            return SearchSuggestDto.builder().titles(List.of()).tags(List.of()).build();
        }
    }
}
