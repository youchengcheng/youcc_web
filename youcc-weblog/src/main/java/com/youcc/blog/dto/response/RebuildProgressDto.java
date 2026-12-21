package com.youcc.blog.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 全量重建进度（API.md 14.5）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RebuildProgressDto {

    /** 是否进行中 */
    private Boolean running;

    /** 已处理数量 */
    private Integer processed;

    /** 总数量 */
    private Integer total;

    /** 开始时间（UTC） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime startedAt;

    /** 完成时间（UTC），未完成/失败时可能为 null */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "UTC")
    private LocalDateTime finishedAt;

    /** 错误信息，无错误为 null */
    private String error;
}
