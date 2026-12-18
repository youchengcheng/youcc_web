package com.youcc.blog.controller.admin;

import com.youcc.blog.common.Result;
import com.youcc.blog.dto.request.CategorySaveRequestDto;
import com.youcc.blog.dto.response.CategoryDto;
import com.youcc.blog.service.CategoryService;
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
 * 管理端分类接口。均需 Bearer 令牌。
 */
@RestController
@RequestMapping("/api/admin/categories")
public class AdminCategoryController {

    /** 分类服务 */
    @Resource
    private CategoryService categoryService;

    /**
     * 全量分类列表（含文章数）。
     */
    @GetMapping("/list")
    public Result<List<CategoryDto>> list() {
        // 管理端统计全部文章（含草稿），不走公开缓存
        return Result.ok(categoryService.listAdmin());
    }

    /**
     * 新建分类。
     */
    @PostMapping("/create")
    public Result<CategoryDto> create(@Valid @RequestBody CategorySaveRequestDto categorySaveRequestDto) {
        // @Valid 校验失败由全局异常处理器转为 40001 + fields
        return Result.ok(categoryService.create(categorySaveRequestDto));
    }

    /**
     * 更新分类（全量覆盖）。
     */
    @PutMapping("/{id}/update")
    public Result<CategoryDto> update(@PathVariable Long id,
                                      @Valid @RequestBody CategorySaveRequestDto categorySaveRequestDto) {
        // 分类不存在返回 40401；slug 冲突返回 40901
        return Result.ok(categoryService.update(id, categorySaveRequestDto));
    }

    /**
     * 删除分类；仍被文章引用时返回 40901。
     */
    @DeleteMapping("/{id}/delete")
    public Result<Void> delete(@PathVariable Long id) {
        // 有文章引用时服务层抛 40901，不会执行删除
        categoryService.delete(id);
        return Result.ok();
    }
}
