package com.youcc.blog.controller.admin;

import com.youcc.blog.common.Result;
import com.youcc.blog.dto.response.IndexStatusDto;
import com.youcc.blog.dto.response.RebuildProgressDto;
import com.youcc.blog.dto.response.RebuildTaskDto;
import com.youcc.blog.service.SearchIndexService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端搜索索引管理接口（API.md 第 14 章）。均需 Bearer 令牌。
 */
@RestController
@RequestMapping("/api/admin/search/index")
public class AdminSearchIndexController {

    @Resource
    private SearchIndexService searchIndexService;

    /**
     * 索引状态。
     */
    @GetMapping("/status")
    public Result<IndexStatusDto> status() {
        return Result.ok(searchIndexService.status());
    }

    /**
     * 全量重建（异步）；已有任务进行中返回 40901。
     */
    @PostMapping("/rebuild")
    public Result<RebuildTaskDto> rebuild() {
        return Result.ok(searchIndexService.rebuild());
    }

    /**
     * 重建单篇。
     */
    @PutMapping("/articles/{slug}")
    public Result<Void> rebuildArticle(@PathVariable String slug) {
        searchIndexService.rebuildArticle(slug);
        return Result.ok();
    }

    /**
     * 删除单篇索引文档。
     */
    @DeleteMapping("/articles/{slug}")
    public Result<Void> deleteArticle(@PathVariable String slug) {
        searchIndexService.deleteArticle(slug);
        return Result.ok();
    }

    /**
     * 全量重建进度。
     */
    @GetMapping("/rebuild/status")
    public Result<RebuildProgressDto> rebuildProgress() {
        return Result.ok(searchIndexService.rebuildProgress());
    }
}
