package com.youcc.blog.controller.publicapi;

import com.youcc.blog.common.PageResult;
import com.youcc.blog.common.Result;
import com.youcc.blog.dto.response.ArticleCardDto;
import com.youcc.blog.dto.response.ArticleDetailDto;
import com.youcc.blog.dto.response.RelatedArticleDto;
import com.youcc.blog.service.ArticleService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公开文章接口。匿名可访问。
 */
@RestController
@RequestMapping("/api/articles")
public class ArticleController {

    /** 文章服务 */
    @Resource
    private ArticleService articleService;

    /**
     * 文章分页列表（仅已发布）。
     */
    @GetMapping
    public Result<PageResult<ArticleCardDto>> list(@RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "10") int size,
                                                   @RequestParam(required = false) Long categoryId,
                                                   @RequestParam(required = false) Long tagId,
                                                   @RequestParam(defaultValue = "latest") String sort) {
        // size 上限 50（与 API 文档 5.1 一致）
        int safeSize = Math.min(Math.max(size, 1), 50);
        int safePage = Math.max(page, 1);
        return Result.ok(articleService.listPublic(safePage, safeSize, categoryId, tagId, sort));
    }

    /**
     * 文章详情（按 slug），不含 contentMd。
     */
    @GetMapping("/{slug}")
    public Result<ArticleDetailDto> detail(@PathVariable String slug) {
        // 不存在或未发布返回 40401
        return Result.ok(articleService.getPublicDetail(slug));
    }

    /**
     * 相关文章（API.md 5.3）。
     */
    @GetMapping("/{slug}/related")
    public Result<List<RelatedArticleDto>> related(@PathVariable String slug,
                                                   @RequestParam(defaultValue = "5") int limit) {
        // limit 限制在 1-10，避免一次取过多
        int safeLimit = Math.min(Math.max(limit, 1), 10);
        return Result.ok(articleService.listRelated(slug, safeLimit));
    }
}
