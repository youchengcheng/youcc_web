package com.youcc.blog.service;

import com.youcc.blog.dto.response.HealthDto;

/**
 * 健康检查服务接口（API.md 9.3）。
 */
public interface HealthService {

    /**
     * 探测 DB / Redis / 搜索 / 存储状态并汇总。
     */
    HealthDto check();
}
