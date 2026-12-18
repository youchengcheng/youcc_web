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
 * 公开分类接口。匿名可访问。
 */
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    /** 分类服务 */
    @Resource
    private CategoryService categoryService;

    /**
     * 分类列表：按 sort 升序，仅统计已发布文章。
     */
    @GetMapping("/list")
    public Result<List<CategoryStatDto>> list() {
        // 只返回公开字段（不含 sort/时间），文章数仅统计 status=1 的文章
        return Result.ok(categoryService.listPublic());
    }
}
