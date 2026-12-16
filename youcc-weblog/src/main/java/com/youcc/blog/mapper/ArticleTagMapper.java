package com.youcc.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.youcc.blog.entity.ArticleTag;

/**
 * 文章-标签关联 Mapper。
 * <p>
 * 表为联合主键，{@code selectById}/{@code updateById} 不可用；
 * 按文章查询/删除请使用条件构造器或自定义 SQL。
 */
public interface ArticleTagMapper extends BaseMapper<ArticleTag> {
}
