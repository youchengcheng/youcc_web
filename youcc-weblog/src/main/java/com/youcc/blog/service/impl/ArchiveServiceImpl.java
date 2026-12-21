package com.youcc.blog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.youcc.blog.common.constant.ArticleConstants;
import com.youcc.blog.dto.response.ArchiveYearDto;
import com.youcc.blog.dto.response.SitemapDataDto;
import com.youcc.blog.entity.Article;
import com.youcc.blog.entity.Category;
import com.youcc.blog.entity.Tag;
import com.youcc.blog.mapper.ArticleMapper;
import com.youcc.blog.mapper.CategoryMapper;
import com.youcc.blog.mapper.TagMapper;
import com.youcc.blog.service.ArchiveService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 归档与 sitemap 数据服务实现。
 */
@Slf4j
@Service
public class ArchiveServiceImpl implements ArchiveService {

    @Resource
    private ArticleMapper articleMapper;

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private TagMapper tagMapper;

    /**
     * 归档：只取已发布文章的 id/title/slug/published_at，内存里按年/月分组。
     */
    @Override
    public List<ArchiveYearDto> listArchives() {
        // 只查归档需要的四列，避免拉取正文大字段
        List<Article> articles = articleMapper.selectList(
                Wrappers.<Article>lambdaQuery()
                        .select(Article::getId, Article::getTitle, Article::getSlug, Article::getPublishedAt)
                        .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED)
                        .isNotNull(Article::getPublishedAt)
                        .orderByDesc(Article::getPublishedAt));

        // TreeMap 倒序保证年份/月份从大到小
        TreeMap<Integer, TreeMap<Integer, List<ArchiveYearDto.ArchiveArticleDto>>> grouped =
                new TreeMap<>(Comparator.reverseOrder());
        for (Article article : articles) {
            int year = article.getPublishedAt().getYear();
            int month = article.getPublishedAt().getMonthValue();
            grouped.computeIfAbsent(year, k -> new TreeMap<>(Comparator.reverseOrder()))
                    .computeIfAbsent(month, k -> new ArrayList<>())
                    .add(ArchiveYearDto.ArchiveArticleDto.builder()
                            .id(article.getId())
                            .title(article.getTitle())
                            .slug(article.getSlug())
                            .publishedAt(article.getPublishedAt())
                            .build());
        }

        List<ArchiveYearDto> result = new ArrayList<>();
        for (Map.Entry<Integer, TreeMap<Integer, List<ArchiveYearDto.ArchiveArticleDto>>> yearEntry : grouped.entrySet()) {
            List<ArchiveYearDto.ArchiveMonthDto> months = new ArrayList<>();
            for (Map.Entry<Integer, List<ArchiveYearDto.ArchiveArticleDto>> monthEntry : yearEntry.getValue().entrySet()) {
                months.add(ArchiveYearDto.ArchiveMonthDto.builder()
                        .month(monthEntry.getKey())
                        .articles(monthEntry.getValue())
                        .build());
            }
            result.add(ArchiveYearDto.builder()
                    .year(yearEntry.getKey())
                    .months(months)
                    .build());
        }
        return result;
    }

    /**
     * sitemap 数据：文章 slug/updatedAt + 分类 slug + 标签 slug（一次查各表，无 N+1）。
     */
    @Override
    public SitemapDataDto sitemapData() {
        List<SitemapDataDto.ArticleItem> articles = articleMapper.selectList(
                        Wrappers.<Article>lambdaQuery()
                                .select(Article::getSlug, Article::getUpdatedAt)
                                .eq(Article::getStatus, ArticleConstants.STATUS_PUBLISHED))
                .stream()
                .map(a -> SitemapDataDto.ArticleItem.builder()
                        .slug(a.getSlug())
                        .updatedAt(a.getUpdatedAt())
                        .build())
                .toList();

        List<String> categories = categoryMapper.selectList(
                        Wrappers.<Category>lambdaQuery()
                                .select(Category::getSlug)
                                .orderByAsc(Category::getSort, Category::getId))
                .stream()
                .map(Category::getSlug)
                .toList();

        List<String> tags = tagMapper.selectList(
                        Wrappers.<Tag>lambdaQuery()
                                .select(Tag::getSlug)
                                .orderByAsc(Tag::getId))
                .stream()
                .map(Tag::getSlug)
                .toList();

        return SitemapDataDto.builder()
                .articles(articles)
                .categories(categories)
                .tags(tags)
                .build();
    }
}
