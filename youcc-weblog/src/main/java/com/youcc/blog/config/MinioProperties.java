package com.youcc.blog.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MinIO 配置，对应 {@code blog.minio.*}。
 * <p>
 * 具体取值统一维护在 application.yml（本地开发对齐 deploy/docker-compose.dev.yml 中的 minio 容器）。
 */
@Data
@ConfigurationProperties(prefix = "blog.minio")
public class MinioProperties {

    /** 服务地址，如 http://localhost:9000（生产为内网容器地址） */
    private String endpoint;

    /** 访问密钥（MinIO 账号） */
    private String accessKey;

    /** 密钥 */
    private String secretKey;

    /** 存储桶名称 */
    private String bucket;

    /**
     * 图片对外访问前缀。Nginx 把 /media 反向代理到 MinIO，
     * 因此数据库只存对象键，URL 由该前缀拼出，域名迁移无需改数据。
     */
    private String publicBaseUrl;
}
