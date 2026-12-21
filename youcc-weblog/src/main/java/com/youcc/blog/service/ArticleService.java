package com.youcc.blog.service;

import com.youcc.blog.common.PageResult;
import com.youcc.blog.dto.request.ArticleDraftRequestDto;
import com.youcc.blog.dto.request.ArticleSaveRequestDto;
import com.youcc.blog.dto.response.ArticleAdminCardDto;
import com.youcc.blog.dto.response.ArticleAdminDetailDto;
import com.youcc.blog.dto.response.ArticleCardDto;
import com.youcc.blog.dto.response.ArticleDetailDto;
import com.youcc.blog.dto.response.DraftSavedDto;
import com.youcc.blog.dto.response.RelatedArticleDto;
import com.youcc.blog.dto.response.SlugAvailableDto;

import java.util.List;

/**
 * 文章服务接口。
 */
public interface ArticleService {

    // ==================== 管理端 ====================

    /**
     * 管理端文章分页列表（含草稿）。
     *
     * @param page    页码，从 1 开始
     * @param size    每页条数
     * @param status  状态筛选：0 草稿 / 1 已发布 / null 全部
     * @param keyword 关键词（匹配标题或 slug），可空
     */
    PageResult<ArticleAdminCardDto> listAdmin(int page, int size, Integer status, String keyword);

    /**
     * 管理端文章编辑详情（含 contentMd、tagIds）。不存在返回 40401。
     */
    ArticleAdminDetailDto getAdminDetail(Long id);

    /**
     * 新建文章：处理 slug、渲染 Markdown 管线、写关联标签。
     */
    ArticleAdminDetailDto create(ArticleSaveRequestDto articleSaveRequestDto);

    /**
     * 更新文章（全量覆盖）。不存在返回 40401，手填 slug 冲突返回 40901。
     */
    ArticleAdminDetailDto update(Long id, ArticleSaveRequestDto articleSaveRequestDto);

    /**
     * 草稿自动保存：轻量更新，不渲染 HTML、不触发索引。
     */
    DraftSavedDto saveDraft(Long id, ArticleDraftRequestDto articleDraftRequestDto);

    /**
     * 发布：status=1，publishedAt 为空时写当前时间。
     */
    void publish(Long id);

    /**
     * 撤回：status=0。
     */
    void unpublish(Long id);

    /**
     * 修改置顶状态。
     */
    void updateTop(Long id, Boolean isTop);

    /**
     * 逻辑删除文章。
     */
    void delete(Long id);

    /**
     * 检查 slug 是否可用；suggest=true 且冲突时返回建议值。
     */
    SlugAvailableDto checkSlugAvailable(String slug, boolean suggest);

    // ==================== 公开 ====================

    /**
     * 公开文章分页列表（仅已发布）。
     *
     * @param page       页码，从 1 开始
     * @param size       每页条数（≤50）
     * @param categoryId 分类筛选，可空
     * @param tagId      标签筛选，可空
     * @param sort       排序：latest（置顶优先+发布时间倒序）/ hot（浏览量倒序）
     */
    PageResult<ArticleCardDto> listPublic(int page, int size, Long categoryId, Long tagId, String sort);

    /**
     * 公开文章详情（按 slug），含前后篇与相关文章。不存在或未发布返回 40401。
     */
    ArticleDetailDto getPublicDetail(String slug);

    /**
     * 相关文章（对应 API.md 5.3）：优先相似检索，当前降级为同标签按浏览量降序。
     *
     * @param slug  文章别名
     * @param limit 返回数量（1-10）
     */
    List<RelatedArticleDto> listRelated(String slug, int limit);
}
