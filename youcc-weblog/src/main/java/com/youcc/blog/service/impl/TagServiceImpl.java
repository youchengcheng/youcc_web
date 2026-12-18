package com.youcc.blog.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.youcc.blog.common.constant.ArticleConstants;
import com.youcc.blog.dto.request.TagSaveRequestDto;
import com.youcc.blog.dto.response.TagDto;
import com.youcc.blog.dto.response.TagStatDto;
import com.youcc.blog.entity.ArticleTag;
import com.youcc.blog.entity.Tag;
import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.exception.BizException;
import com.youcc.blog.mapper.ArticleTagMapper;
import com.youcc.blog.mapper.TagMapper;
import com.youcc.blog.service.TagService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 标签服务实现。
 */
@Slf4j
@Service
public class TagServiceImpl implements TagService {

    /** 标签 Mapper */
    @Resource
    private TagMapper tagMapper;

    /** 文章-标签关联 Mapper（统计文章数、删除关联） */
    @Resource
    private ArticleTagMapper articleTagMapper;

    /**
     * 公开标签列表：按已发布文章数降序（相同则按 id 升序），仅统计已发布文章。
     */
    @Override
    public List<TagStatDto> listPublic() {
        // 全量标签
        List<Tag> tags = tagMapper.selectList(Wrappers.<Tag>lambdaQuery());
        // 每个标签下「已发布」文章数（一次 JOIN 分组查询，避免 N+1）
        Map<Long, Long> counts = countArticlesByTag(ArticleConstants.STATUS_PUBLISHED);
        // 拼装公开 DTO：只暴露 id/name/slug/articleCount
        return tags.stream()
                .map(tag -> TagStatDto.builder()
                        .id(tag.getId())
                        .name(tag.getName())
                        .slug(tag.getSlug())
                        .articleCount(counts.getOrDefault(tag.getId(), 0L))
                        .build())
                // 标签云习惯：使用次数多的靠前，次数相同按 id 升序保证稳定
                .sorted(Comparator.comparing(TagStatDto::getArticleCount).reversed()
                        .thenComparing(TagStatDto::getId))
                .toList();
    }

    /**
     * 管理端标签列表：全量，articleCount 含草稿。
     */
    @Override
    public List<TagDto> listAdmin() {
        // 全量标签按 id 升序
        List<Tag> tags = tagMapper.selectList(
                Wrappers.<Tag>lambdaQuery().orderByAsc(Tag::getId));
        // 管理端统计全部文章（含草稿，逻辑删除的自动排除）
        Map<Long, Long> counts = countArticlesByTag(null);
        // 标签无文章时计数回退为 0
        return tags.stream()
                .map(tag -> toDto(tag, counts.getOrDefault(tag.getId(), 0L)))
                .toList();
    }

    /**
     * 新建标签：校验 name/slug 唯一后插入，新标签文章数为 0。
     */
    @Override
    public TagDto create(TagSaveRequestDto tagSaveRequestDto) {
        // name 与 slug 均全局唯一，冲突返回 40901
        checkUnique(tagSaveRequestDto.getName(), tagSaveRequestDto.getSlug(), null);
        LocalDateTime now = LocalDateTime.now();
        // 组装实体：创建时间由服务端赋值（项目不使用自动填充）
        Tag tag = Tag.builder()
                .name(tagSaveRequestDto.getName())
                .slug(tagSaveRequestDto.getSlug())
                .createdAt(now)
                .build();
        tagMapper.insert(tag);
        // 返回新建结果：新标签尚未关联文章，文章数恒为 0
        log.info("新增标签 id={} name={} slug={}", tag.getId(), tag.getName(), tag.getSlug());
        return toDto(tag, 0L);
    }

    /**
     * 更新标签：全量覆盖名称/别名，唯一校验排除自身。
     */
    @Override
    public TagDto update(Long id, TagSaveRequestDto tagSaveRequestDto) {
        // 标签必须存在
        Tag existing = tagMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "标签不存在");
        }
        // name/slug 唯一性校验需排除自身（允许保存时不变）
        checkUnique(tagSaveRequestDto.getName(), tagSaveRequestDto.getSlug(), id);
        // 全量覆盖可编辑字段（tag 表无 updated_at）
        tagMapper.updateById(Tag.builder()
                .id(id)
                .name(tagSaveRequestDto.getName())
                .slug(tagSaveRequestDto.getSlug())
                .build());
        log.info("更新标签 id={} name={} slug={}", id, tagSaveRequestDto.getName(), tagSaveRequestDto.getSlug());
        // 返回最新数据与文章数（口径与管理端列表一致，含草稿）
        Tag updated = tagMapper.selectById(id);
        Map<Long, Long> counts = countArticlesByTag(null);
        return toDto(updated, counts.getOrDefault(id, 0L));
    }

    /**
     * 删除标签：先清理 article_tag 关联再删标签。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        // 标签必须存在
        Tag existing = tagMapper.selectById(id);
        if (existing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "标签不存在");
        }
        // 清理文章-标签关联（表无逻辑删除字段，直接物理删除）
        articleTagMapper.delete(Wrappers.<ArticleTag>lambdaQuery().eq(ArticleTag::getTagId, id));
        // 物理删除标签（tag 表无逻辑删除字段）
        tagMapper.deleteById(id);
        log.info("删除标签 id={} name={}", id, existing.getName());
    }

    /**
     * 统计各标签下的文章数；status 为 null 时统计全部（含草稿），逻辑删除的文章自动排除。
     */
    private Map<Long, Long> countArticlesByTag(Integer status) {
        List<Map<String, Object>> rows = articleTagMapper.countArticlesByTag(status);
        Map<Long, Long> counts = new HashMap<>();
        for (Map<String, Object> row : rows) {
            // tag_id 为 BIGINT，统一按 Number 取值再转 Long，避免驱动返回类型差异
            Object tagId = row.get("tag_id");
            Object cnt = row.get("cnt");
            if (tagId instanceof Number idValue && cnt instanceof Number countValue) {
                counts.put(idValue.longValue(), countValue.longValue());
            }
        }
        return counts;
    }

    /**
     * 校验 name 与 slug 唯一；excludeId 不为 null 时排除该标签自身（更新场景）。
     */
    private void checkUnique(String name, String slug, Long excludeId) {
        // name 唯一（tag 表 uk_name）
        if (existsByColumn(Tag::getName, name, excludeId)) {
            throw new BizException(ErrorCode.CONFLICT, "标签名称已存在");
        }
        // slug 唯一（tag 表 uk_slug）
        if (existsByColumn(Tag::getSlug, slug, excludeId)) {
            throw new BizException(ErrorCode.CONFLICT, "标签别名已存在");
        }
    }

    /**
     * 判断指定列的值是否已被其他标签占用。
     */
    private boolean existsByColumn(SFunction<Tag, String> column, String value, Long excludeId) {
        Long count = tagMapper.selectCount(
                Wrappers.<Tag>lambdaQuery()
                        .eq(column, value)
                        .ne(excludeId != null, Tag::getId, excludeId));
        return count != null && count > 0;
    }

    /**
     * 实体转管理端 DTO。
     */
    private TagDto toDto(Tag tag, Long articleCount) {
        // 逐字段映射，避免把实体直接暴露给前端
        return TagDto.builder()
                .id(tag.getId())
                .name(tag.getName())
                .slug(tag.getSlug())
                .articleCount(articleCount)
                .createdAt(tag.getCreatedAt())
                .build();
    }
}
