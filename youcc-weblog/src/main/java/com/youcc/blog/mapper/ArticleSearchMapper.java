package com.youcc.blog.mapper;

import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 搜索降级/联想用的自定义 SQL Mapper（无对应实体）。
 * SQL 定义见 resources/mapper/ArticleSearchMapper.xml。
 */
public interface ArticleSearchMapper {

    /**
     * MySQL FULLTEXT 布尔模式检索（降级通道）。
     *
     * @param keyword    布尔模式关键词
     * @param categoryId 分类 ID，可空
     * @param articleIds 标签筛选出的文章 ID 集合，可空
     * @param yearStart  年份起始时间（含），可空
     * @param yearEnd    年份结束时间（不含），可空
     * @param sort       排序：relevance / latest / hot
     * @param offset     偏移量
     * @param size       每页条数
     * @return 每行包含 id 与 score
     */
    List<Map<String, Object>> searchFulltext(@Param("keyword") String keyword,
                                             @Param("categoryId") Long categoryId,
                                             @Param("articleIds") List<Long> articleIds,
                                             @Param("yearStart") LocalDateTime yearStart,
                                             @Param("yearEnd") LocalDateTime yearEnd,
                                             @Param("sort") String sort,
                                             @Param("offset") int offset,
                                             @Param("size") int size);

    /**
     * MySQL FULLTEXT 命中总数。
     */
    long countFulltext(@Param("keyword") String keyword,
                       @Param("categoryId") Long categoryId,
                       @Param("articleIds") List<Long> articleIds,
                       @Param("yearStart") LocalDateTime yearStart,
                       @Param("yearEnd") LocalDateTime yearEnd);

    /**
     * 标题联想（最多 5 条）。
     */
    List<Map<String, Object>> suggestTitles(@Param("q") String q);

    /**
     * 标签联想（最多 3 条）。
     */
    List<Map<String, Object>> suggestTags(@Param("q") String q);
}
