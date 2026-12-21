package com.youcc.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.youcc.blog.entity.Article;
import org.apache.ibatis.annotations.Param;

/**
 * 文章 Mapper。逻辑删除由 {@code Article.deleted} 上的 {@code @TableLogic} 生效。
 */
public interface ArticleMapper extends BaseMapper<Article> {

    /**
     * 按 slug 统计文章数（<b>包含</b>逻辑删除的文章）。
     * <p>
     * article 表的唯一索引 {@code uk_slug} 覆盖全部行，逻辑删除的文章仍占用 slug，
     * 因此唯一性校验不能走 {@code @TableLogic} 自动追加 {@code deleted = 0} 的默认查询。
     * SQL 定义见 resources/mapper/ArticleMapper.xml。
     *
     * @param slug     待检查的 slug
     * @param excludeId 需排除的文章 ID（更新场景排除自身），可空
     * @return 占用该 slug 的文章数
     */
    long countBySlug(@Param("slug") String slug, @Param("excludeId") Long excludeId);
}
