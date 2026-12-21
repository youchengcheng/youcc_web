package com.youcc.blog.controller.publicapi;

import com.youcc.blog.common.Result;
import com.youcc.blog.dto.response.ArchiveYearDto;
import com.youcc.blog.dto.response.SitemapDataDto;
import com.youcc.blog.service.ArchiveService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公开归档与 sitemap 数据接口。匿名可访问。
 */
@RestController
@RequestMapping("/api")
public class ArchiveController {

    /** 归档服务 */
    @Resource
    private ArchiveService archiveService;

    /**
     * 归档（API.md 7.3）。
     */
    @GetMapping("/archives")
    public Result<List<ArchiveYearDto>> archives() {
        return Result.ok(archiveService.listArchives());
    }

    /**
     * sitemap 数据（API.md 7.4）。
     */
    @GetMapping("/sitemap-data")
    public Result<SitemapDataDto> sitemapData() {
        return Result.ok(archiveService.sitemapData());
    }
}
