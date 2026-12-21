package com.youcc.blog.service;

import com.youcc.blog.dto.response.IndexStatusDto;
import com.youcc.blog.dto.response.RebuildProgressDto;
import com.youcc.blog.dto.response.RebuildTaskDto;

/**
 * 搜索索引管理服务接口（对应 API.md 第 14 章）。
 */
public interface SearchIndexService {

    /**
     * 索引状态：开关、健康、文档数、MySQL 已发布数、上次重建时间。
     */
    IndexStatusDto status();

    /**
     * 全量重建（异步）：Redis 锁防并发，进行中返回 40901。
     */
    RebuildTaskDto rebuild();

    /**
     * 重建单篇：从 MySQL 读取并覆盖该文档。
     */
    void rebuildArticle(String slug);

    /**
     * 删除单篇索引文档。
     */
    void deleteArticle(String slug);

    /**
     * 全量重建进度。
     */
    RebuildProgressDto rebuildProgress();
}
