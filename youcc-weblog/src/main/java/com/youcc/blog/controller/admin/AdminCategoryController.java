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
 * 管理端分类接口。
 */
@RestController
@RequestMapping("/api/admin/categories")
public class AdminCategoryController {

    @Resource
    private CategoryService categoryService;

    /**
     * 全量分类列表（含文章数）。
     */
    @GetMapping
    public Result<List<CategoryDto>> list() {
        return Result.ok(categoryService.listAdmin());
    }

    /**
     * 新建分类。
     */
    @PostMapping
    public Result<CategoryDto> create(@Valid @RequestBody CategorySaveRequestDto categorySaveRequestDto) {
        return Result.ok(categoryService.create(categorySaveRequestDto));
    }

    /**
     * 更新分类（全量覆盖）。
     */
    @PutMapping("/{id}")
    public Result<CategoryDto> update(@PathVariable Long id,
                                      @Valid @RequestBody CategorySaveRequestDto categorySaveRequestDto) {
        return Result.ok(categoryService.update(id, categorySaveRequestDto));
    }

    /**
     * 删除分类；仍被文章引用时返回 40901。
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.ok();
    }
}
