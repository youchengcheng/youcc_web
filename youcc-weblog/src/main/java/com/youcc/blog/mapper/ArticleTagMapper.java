package com.youcc.blog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.youcc.blog.entity.ArticleTag;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 文章-标签关联 Mapper。
 * <p>
 * 表为联合主键，{@code selectById}/{@code updateById} 不可用；
 * 按文章查询/删除请使用条件构造器或自定义 SQL。
 */
public interface ArticleTagMapper extends BaseMapper<ArticleTag> {

    /**
     * 统计各标签下的文章数（需关联 article 表过滤逻辑删除与状态）。
     * <p>
     * 关联表本身无删除标记，逻辑删除与状态过滤都在 article 上，故用自定义 SQL；
     * SQL 定义见 resources/mapper/ArticleTagMapper.xml。
     *
     * @param status 文章状态；null 表示统计全部（含草稿）
     * @return 每行包含 tag_id 与 cnt 两列
     */
    List<Map<String, Object>> countArticlesByTag(@Param("status") Integer status);
}
