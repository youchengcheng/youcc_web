package com.youcc.blog.controller.admin;

import com.youcc.blog.common.PageResult;
import com.youcc.blog.common.Result;
import com.youcc.blog.dto.request.ArticleDraftRequestDto;
import com.youcc.blog.dto.request.ArticleSaveRequestDto;
import com.youcc.blog.dto.request.ArticleTopRequestDto;
import com.youcc.blog.dto.response.ArticleAdminCardDto;
import com.youcc.blog.dto.response.ArticleAdminDetailDto;
import com.youcc.blog.dto.response.DraftSavedDto;
import com.youcc.blog.dto.response.SlugAvailableDto;
import com.youcc.blog.service.ArticleService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端文章接口。均需 Bearer 令牌。
 */
@RestController
@RequestMapping("/api/admin/articles")
public class AdminArticleController {

    /** 文章服务 */
    @Resource
    private ArticleService articleService;

    /**
     * 管理端文章分页列表（含草稿）。
     */
    @GetMapping
    public Result<PageResult<ArticleAdminCardDto>> list(@RequestParam(defaultValue = "1") int page,
                                                        @RequestParam(defaultValue = "10") int size,
                                                        @RequestParam(required = false) Integer status,
                                                        @RequestParam(required = false) String keyword) {
        // status 为空字符串时 Spring 自动转为 null（表示全部）
        return Result.ok(articleService.listAdmin(page, size, status, keyword));
    }

    /**
     * slug 可用性检查；suggest=1 时冲突返回建议值。
     */
    @GetMapping("/slug-available")
    public Result<SlugAvailableDto> slugAvailable(@RequestParam String slug,
                                                  @RequestParam(defaultValue = "0") int suggest) {
        // 注意：该路由必须声明在 /{id} 之前，否则 "slug-available" 会被当作 id 匹配
        return Result.ok(articleService.checkSlugAvailable(slug, suggest == 1));
    }

    /**
     * 编辑详情：包含 contentMd 与 tagIds。
     */
    @GetMapping("/{id}")
    public Result<ArticleAdminDetailDto> detail(@PathVariable Long id) {
        // 文章不存在返回 40401
        return Result.ok(articleService.getAdminDetail(id));
    }

    /**
     * 新建文章。
     */
    @PostMapping
    public Result<ArticleAdminDetailDto> create(@Valid @RequestBody ArticleSaveRequestDto articleSaveRequestDto) {
        // @Valid 校验失败由全局异常处理器转为 40001 + fields
        return Result.ok(articleService.create(articleSaveRequestDto));
    }

    /**
     * 更新文章（全量覆盖）。
     */
    @PutMapping("/{id}")
    public Result<ArticleAdminDetailDto> update(@PathVariable Long id,
                                                @Valid @RequestBody ArticleSaveRequestDto articleSaveRequestDto) {
        // 不存在返回 40401；手填 slug 冲突返回 40901
        return Result.ok(articleService.update(id, articleSaveRequestDto));
    }

    /**
     * 草稿自动保存：轻量更新，不渲染 HTML、不触发索引。
     */
    @PutMapping("/{id}/draft")
    public Result<DraftSavedDto> saveDraft(@PathVariable Long id,
                                           @Valid @RequestBody ArticleDraftRequestDto articleDraftRequestDto) {
        // 返回保存时间供前端展示「已保存」
        return Result.ok(articleService.saveDraft(id, articleDraftRequestDto));
    }

    /**
     * 发布：转为已发布，publishedAt 为空时写当前时间。
     */
    @PutMapping("/{id}/publish")
    public Result<Void> publish(@PathVariable Long id) {
        articleService.publish(id);
        return Result.ok();
    }

    /**
     * 撤回：转为草稿。
     */
    @PutMapping("/{id}/unpublish")
    public Result<Void> unpublish(@PathVariable Long id) {
        articleService.unpublish(id);
        return Result.ok();
    }

    /**
     * 置顶 / 取消置顶。
     */
    @PutMapping("/{id}/top")
    public Result<Void> updateTop(@PathVariable Long id,
                                  @Valid @RequestBody ArticleTopRequestDto articleTopRequestDto) {
        articleService.updateTop(id, articleTopRequestDto.getIsTop());
        return Result.ok();
    }

    /**
     * 逻辑删除文章。
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        articleService.delete(id);
        return Result.ok();
    }
}
