package com.youcc.blog.controller.publicapi;

import com.youcc.blog.common.Result;
import com.youcc.blog.dto.response.CategoryStatDto;
import com.youcc.blog.service.CategoryService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公开分类接口。
 */
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    @Resource
    private CategoryService categoryService;

    /**
     * 分类列表：按 sort 升序，仅统计已发布文章。
     */
    @GetMapping
    public Result<List<CategoryStatDto>> list() {
        return Result.ok(categoryService.listPublic());
    }
}
