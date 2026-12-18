package com.youcc.blog.service;

import com.youcc.blog.dto.request.TagSaveRequestDto;
import com.youcc.blog.dto.response.TagDto;
import com.youcc.blog.dto.response.TagStatDto;

import java.util.List;

/**
 * 标签服务接口。
 */
public interface TagService {

    /**
     * 公开标签列表：按已发布文章数降序，articleCount 仅统计已发布文章。
     */
    List<TagStatDto> listPublic();

    /**
     * 管理端标签列表：全量，articleCount 含草稿。
     */
    List<TagDto> listAdmin();

    /**
     * 新建标签（校验 name 与 slug 唯一）。
     */
    TagDto create(TagSaveRequestDto tagSaveRequestDto);

    /**
     * 更新标签（全量覆盖，校验 name 与 slug 唯一且排除自身）。
     */
    TagDto update(Long id, TagSaveRequestDto tagSaveRequestDto);

    /**
     * 删除标签并清理 article_tag 关联。
     */
    void delete(Long id);
}
