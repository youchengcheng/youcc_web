package com.youcc.blog.service;

import com.youcc.blog.dto.response.ArchiveYearDto;
import com.youcc.blog.dto.response.SitemapDataDto;

import java.util.List;

/**
 * 归档与 sitemap 数据服务接口。
 */
public interface ArchiveService {

    /**
     * 归档：已发布文章按年/月分组（倒序）。
     */
    List<ArchiveYearDto> listArchives();

    /**
     * sitemap 数据：已发布文章的 slug/更新时间、分类 slug、标签 slug。
     */
    SitemapDataDto sitemapData();
}
