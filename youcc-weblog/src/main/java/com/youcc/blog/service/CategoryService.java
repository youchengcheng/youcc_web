package com.youcc.blog.service;

import com.youcc.blog.dto.request.CategorySaveRequestDto;
import com.youcc.blog.dto.response.CategoryDto;
import com.youcc.blog.dto.response.CategoryStatDto;

import java.util.List;

/**
 * 分类服务接口。
 */
public interface CategoryService {

    /**
     * 公开分类列表：按 sort 升序，articleCount 仅统计已发布文章。
     */
    List<CategoryStatDto> listPublic();

    /**
     * 管理端分类列表：全量，按 sort 升序，articleCount 含草稿。
     */
    List<CategoryDto> listAdmin();

    /**
     * 新建分类（校验 slug 唯一）。
     */
    CategoryDto create(CategorySaveRequestDto categorySaveRequestDto);

    /**
     * 更新分类（全量覆盖，校验 slug 唯一且排除自身）。
     */
    CategoryDto update(Long id, CategorySaveRequestDto categorySaveRequestDto);

    /**
     * 删除分类；仍被文章引用时抛出 40901。
     */
    void delete(Long id);
}
