package com.youcc.blog.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.youcc.blog.common.constant.ArticleConstants;
import com.youcc.blog.dto.request.CategorySaveRequestDto;
import com.youcc.blog.dto.response.CategoryDto;
import com.youcc.blog.dto.response.CategoryStatDto;
import com.youcc.blog.entity.Article;
import com.youcc.blog.entity.Category;
import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.exception.BizException;
import com.youcc.blog.mapper.ArticleMapper;
import com.youcc.blog.mapper.CategoryMapper;
import com.youcc.blog.service.CategoryService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 分类服务实现。
 */
@Slf4j
@Service
public class CategoryServiceImpl implements CategoryService {

    @Resource
    private CategoryMapper categoryMapper;

    @Resource
    private ArticleMapper articleMapper;

    @Override
    public List<CategoryStatDto> listPublic() {
        // 分类按 sort 升序（sort 相同的按 id 升序，保证顺序稳定）
        List<Category> categories = categoryMapper.selectList(
                Wrappers.<Category>lambdaQuery().orderByAsc(Category::getSort, Category::getId));
        // 每个分类下「已发布」文章数
        Map<Long, Long> counts = countArticlesByCategory(ArticleConstants.STATUS_PUBLISHED);
        return categories.stream()
                .map(category -> CategoryStatDto.builder()
                        .id(category.getId())
                        .name(category.getName())
                        .slug(category.getSlug())
                        .description(category.getDescription())
                        .articleCount(counts.getOrDefault(category.getId(), 0L))
                        .build())
                .toList();
    }

    @Override
    public List<CategoryDto> listAdmin() {
        // 分类按 sort 升序
        List<Category> categories = categoryMapper.selectList(
                Wrappers.<Category>lambdaQuery().orderByAsc(Category::getSort, Category::getId));
        // 管理端统计全部文章（含草稿）
        Map<Long, Long> counts = countArticlesByCategory(null);
        return categories.stream()
                .map(category -> toDto(category, counts.getOrDefault(category.getId(), 0L)))
                .toList();
    }

    @Override
    public CategoryDto create(CategorySaveRequestDto categorySaveRequestDto) {
        // slug 全局唯一，冲突返回 40901
        checkSlugUnique(categorySaveRequestDto.getSlug(), null);
        LocalDateTime now = LocalDateTime.now();
        Category category = Category.builder()
                .name(categorySaveRequestDto.getName())
                .slug(categorySaveRequestDto.getSlug())
                .description(categorySaveRequestDto.getDescription())
                // sort 不传默认 0
                .sort(categorySaveRequestDto.getSort() == null ? 0 : categorySaveRequestDto.getSort())
                .createdAt(now)
                .updatedAt(now)
                .build();
        categoryMapper.insert(category);
        log.info("新增分类 id={} name={} slug={}", category.getId(), category.getName(), category.getSlug());
        return toDto(category, 0L);
    }

    @Override
    public CategoryDto update(Long id, CategorySaveRequestDto categorySaveRequestDto) {
        // 分类必须存在
        Category existing = categoryMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "分类不存在");
        }
        // slug 唯一性校验需排除自身
        checkSlugUnique(categorySaveRequestDto.getSlug(), id);
        categoryMapper.updateById(Category.builder()
                .id(id)
                .name(categorySaveRequestDto.getName())
                .slug(categorySaveRequestDto.getSlug())
                .description(categorySaveRequestDto.getDescription())
                .sort(categorySaveRequestDto.getSort() == null ? 0 : categorySaveRequestDto.getSort())
                .updatedAt(LocalDateTime.now())
                .build());
        log.info("更新分类 id={} name={} slug={}", id, categorySaveRequestDto.getName(), categorySaveRequestDto.getSlug());
        // 返回最新数据与文章数
        Category updated = categoryMapper.selectById(id);
        Map<Long, Long> counts = countArticlesByCategory(null);
        return toDto(updated, counts.getOrDefault(id, 0L));
    }

    @Override
    public void delete(Long id) {
        // 分类必须存在
        Category existing = categoryMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "分类不存在");
        }
        // 仍被文章引用（含草稿）时禁止删除
        Long articleCount = articleMapper.selectCount(
                Wrappers.<Article>lambdaQuery().eq(Article::getCategoryId, id));
        if (articleCount != null && articleCount > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该分类下仍有文章，无法删除");
        }
        categoryMapper.deleteById(id);
        log.info("删除分类 id={} name={}", id, existing.getName());
    }

    /**
     * 统计各分类下的文章数；status 为 null 时统计全部（含草稿），逻辑删除的文章自动排除。
     */
    private Map<Long, Long> countArticlesByCategory(Integer status) {
        QueryWrapper<Article> queryWrapper = new QueryWrapper<>();
        // 只取分类 ID 与计数两列，按分类分组
        queryWrapper.select("category_id", "COUNT(*) AS cnt")
                .isNotNull("category_id")
                .groupBy("category_id");
        if (status != null) {
            queryWrapper.eq("status", status);
        }
        List<Map<String, Object>> rows = articleMapper.selectMaps(queryWrapper);
        Map<Long, Long> counts = new HashMap<>();
        for (Map<String, Object> row : rows) {
            // category_id 为 BIGINT，统一按 Number 取值再转 Long，避免驱动返回类型差异
            Object categoryId = row.get("category_id");
            Object cnt = row.get("cnt");
            if (categoryId instanceof Number idValue && cnt instanceof Number countValue) {
                counts.put(idValue.longValue(), countValue.longValue());
            }
        }
        return counts;
    }

    /**
     * 校验 slug 唯一；excludeId 不为 null 时排除该分类自身（更新场景）。
     */
    private void checkSlugUnique(String slug, Long excludeId) {
        Long count = categoryMapper.selectCount(
                Wrappers.<Category>lambdaQuery()
                        .eq(Category::getSlug, slug)
                        .ne(excludeId != null, Category::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ErrorCode.CONFLICT, "分类别名已存在");
        }
    }

    /**
     * 实体转管理端 DTO。
     */
    private CategoryDto toDto(Category category, Long articleCount) {
        return CategoryDto.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .sort(category.getSort())
                .articleCount(articleCount)
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .build();
    }
}
