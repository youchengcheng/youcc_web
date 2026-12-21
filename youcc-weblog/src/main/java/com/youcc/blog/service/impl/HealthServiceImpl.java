package com.youcc.blog.service.impl;

import com.youcc.blog.config.MinioProperties;
import com.youcc.blog.config.SearchProperties;
import com.youcc.blog.dto.response.HealthDto;
import com.youcc.blog.service.HealthService;
import io.minio.BucketExistsArgs;
import io.minio.MinioClient;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查服务实现。
 * <p>
 * 各依赖探测都走短超时：DB 用连接校验、Redis 用 PING、MinIO 用 bucketExists；
 * 搜索在 M2 阶段只判断开关（Meilisearch 客户端在 M4 接入后再做真实探测）。
 */
@Slf4j
@Service
public class HealthServiceImpl implements HealthService {

    /** 状态值：正常 */
    private static final String UP = "UP";

    /** 状态值：异常 */
    private static final String DOWN = "DOWN";

    /** 状态值：已关闭（如搜索开关关闭） */
    private static final String DISABLED = "DISABLED";

    @Resource
    private DataSource dataSource;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private SearchProperties searchProperties;

    @Resource
    private com.youcc.blog.search.SearchAvailability searchAvailability;

    @Resource
    private MinioClient minioClient;

    @Resource
    private MinioProperties minioProperties;

    @Override
    public HealthDto check() {
        Map<String, String> components = new LinkedHashMap<>();
        String db = checkDb();
        String redis = checkRedis();
        String search = checkSearch();
        String storage = checkStorage();
        components.put("db", db);
        components.put("redis", redis);
        components.put("search", search);
        components.put("storage", storage);

        // 汇总：DB 异常整体 DOWN；其他依赖异常为 DEGRADED；全部正常 UP
        String overall;
        if (DOWN.equals(db)) {
            overall = DOWN;
        } else if (DOWN.equals(redis) || DOWN.equals(search) || DOWN.equals(storage)) {
            overall = "DEGRADED";
        } else {
            overall = UP;
        }
        // 搜索关闭或不可用视为降级（与搜索结果标记一致）
        boolean searchDegraded = DISABLED.equals(search) || DOWN.equals(search);
        return HealthDto.builder()
                .status(overall)
                .components(components)
                .searchDegraded(searchDegraded)
                .build();
    }

    /**
     * DB 探测：取连接并校验有效性。
     */
    private String checkDb() {
        try (Connection connection = dataSource.getConnection()) {
            return connection.isValid(1) ? UP : DOWN;
        } catch (Exception e) {
            log.warn("健康检查 DB 不可用: {}", e.toString());
            return DOWN;
        }
    }

    /**
     * Redis 探测：PING。
     */
    private String checkRedis() {
        try {
            String pong = stringRedisTemplate.execute((RedisCallback<String>) connection -> connection.ping());
            return pong != null ? UP : DOWN;
        } catch (Exception e) {
            log.warn("健康检查 Redis 不可用: {}", e.toString());
            return DOWN;
        }
    }

    /**
     * 搜索探测：开关关闭为 DISABLED；开启时用 SearchAvailability（30s 缓存）判断 Meilisearch 健康。
     */
    private String checkSearch() {
        if (!searchProperties.isEnabled()) {
            return DISABLED;
        }
        return searchAvailability.isAvailable() ? UP : DOWN;
    }

    /**
     * 存储探测：MinIO bucket 是否存在。
     */
    private String checkStorage() {
        try {
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .build());
            return exists ? UP : DOWN;
        } catch (Exception e) {
            log.warn("健康检查 MinIO 不可用: {}", e.toString());
            return DOWN;
        }
    }
}
