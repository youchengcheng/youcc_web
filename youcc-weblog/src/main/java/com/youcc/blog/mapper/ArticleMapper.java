package com.youcc.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.youcc.blog.entity.Article;

/**
 * 文章 Mapper。逻辑删除由 {@code Article.deleted} 上的 {@code @TableLogic} 生效。
 */
public interface ArticleMapper extends BaseMapper<Article> {
}
