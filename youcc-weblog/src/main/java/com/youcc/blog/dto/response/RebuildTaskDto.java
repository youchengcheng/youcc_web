package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 全量重建任务响应（API.md 14.2）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RebuildTaskDto {

    /** 任务 ID，形如 rebuild-1765756800 */
    private String taskId;

    /** 开始时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime startedAt;
}
