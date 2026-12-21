package com.youcc.blog.controller.publicapi;

import com.youcc.blog.common.Result;
import com.youcc.blog.dto.response.HealthDto;
import com.youcc.blog.service.HealthService;
import jakarta.annotation.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公开健康检查接口（API.md 9.3）。匿名可访问。
 */
@RestController
public class HealthController {

    /** 健康检查服务 */
    @Resource
    private HealthService healthService;

    /**
     * 依赖状态检查：DB 异常返回 503，其余情况 HTTP 200（整体状态见 data.status）。
     */
    @GetMapping("/api/health")
    public ResponseEntity<Result<HealthDto>> health() {
        HealthDto health = healthService.check();
        // DB DOWN 时 HTTP 503；响应体仍带完整诊断信息
        HttpStatus httpStatus = "DOWN".equals(health.getStatus())
                ? HttpStatus.SERVICE_UNAVAILABLE
                : HttpStatus.OK;
        return ResponseEntity.status(httpStatus).body(Result.ok(health));
    }
}
