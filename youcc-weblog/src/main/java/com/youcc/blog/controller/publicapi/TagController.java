package com.youcc.blog.controller.publicapi;

import com.youcc.blog.common.Result;
import com.youcc.blog.dto.response.TagStatDto;
import com.youcc.blog.service.TagService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 公开标签接口。匿名可访问。
 */
@RestController
@RequestMapping("/api/tags")
public class TagController {

    /** 标签服务 */
    @Resource
    private TagService tagService;

    /**
     * 标签列表：按已发布文章数降序，仅统计已发布文章。
     */
    @GetMapping("/list")
    public Result<List<TagStatDto>> list() {
        // 只返回公开字段（不含时间），文章数仅统计 status=1 的文章
        return Result.ok(tagService.listPublic());
    }
}
