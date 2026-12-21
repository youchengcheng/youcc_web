package com.youcc.blog.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 健康检查响应（对应 API.md 9.3）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HealthDto {

    /** 整体状态：UP / DEGRADED（非 DB 依赖异常）/ DOWN（DB 异常） */
    private String status;

    /** 各依赖状态：db / redis / search / storage，取值 UP / DOWN / DISABLED */
    private Map<String, String> components;

    /** 搜索是否处于降级（不可用或已关闭） */
    private Boolean searchDegraded;
}
