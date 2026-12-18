package com.youcc.blog.controller.admin;

import com.youcc.blog.common.Result;
import com.youcc.blog.dto.request.TagSaveRequestDto;
import com.youcc.blog.dto.response.TagDto;
import com.youcc.blog.service.TagService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端标签接口。均需 Bearer 令牌。
 */
@RestController
@RequestMapping("/api/admin/tags")
public class
AdminTagController {

    /** 标签服务 */
    @Resource
    private TagService tagService;

    /**
     * 全量标签列表（含文章数）。
     */
    @GetMapping("/list")
    public Result<List<TagDto>> list() {
        // 管理端统计全部文章（含草稿），不走公开缓存
        return Result.ok(tagService.listAdmin());
    }

    /**
     * 新建标签。
     */
    @PostMapping("/create")
    public Result<TagDto> create(@Valid @RequestBody TagSaveRequestDto tagSaveRequestDto) {
        // @Valid 校验失败由全局异常处理器转为 40001 + fields
        return Result.ok(tagService.create(tagSaveRequestDto));
    }

    /**
     * 更新标签（全量覆盖）。
     */
    @PutMapping("/{id}/update")
    public Result<TagDto> update(@PathVariable Long id,
                                 @Valid @RequestBody TagSaveRequestDto tagSaveRequestDto) {
        // 标签不存在返回 40401；name/slug 冲突返回 40901
        return Result.ok(tagService.update(id, tagSaveRequestDto));
    }

    /**
     * 删除标签；同时清理 article_tag 关联。
     */
    @DeleteMapping("/{id}/delete")
    public Result<Void> delete(@PathVariable Long id) {
        // 关联清理与删除在同一事务内执行
        tagService.delete(id);
        return Result.ok();
    }
}
