package com.youcc.blog.service;

import com.youcc.blog.config.MinioProperties;
import com.youcc.blog.enums.ErrorCode;
import com.youcc.blog.exception.BizException;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * MinIO 文件存储服务。
 * <p>
 * 约定：数据库只存对象键（如 {@code 2026/12/7f3a1c.webp}），
 * 对外 URL 由 {@link MinioProperties#getPublicBaseUrl()} 拼出，即 {@code /media/{objectKey}}，
 * 由 Nginx 反向代理到 MinIO。
 */
@Slf4j
@Service
public class MinioService {

    /** 允许上传的图片扩展名（小写） */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");

    private static final DateTimeFormatter MONTH_DIR = DateTimeFormatter.ofPattern("yyyy/MM");

    @Resource
    private MinioClient minioClient;

    @Resource
    private MinioProperties properties;

    /** bucket 是否已确认存在，避免每次上传都检查 */
    private volatile boolean bucketChecked = false;

    /**
     * 上传图片，返回对象键。
     * <p>
     * 服务端重命名为 UUID，不保留原始文件名（防路径注入与重名冲突）。
     *
     * @param file 上传的文件
     * @return 对象键，如 {@code 2026/12/7f3a1c9b2d.webp}
     */
    public String upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "上传文件不能为空");
        }
        String extension = extensionOf(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "仅支持 jpg/png/webp/gif 格式的图片");
        }

        ensureBucket();

        String objectKey = LocalDate.now().format(MONTH_DIR) + "/"
                + UUID.randomUUID().toString().replace("-", "") + "." + extension;
        try (InputStream in = file.getInputStream()) {
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectKey)
                    .stream(in, file.getSize(), -1)
                    .contentType(file.getContentType())
                    .build());
            log.info("图片上传成功: {} ({} bytes)", objectKey, file.getSize());
            return objectKey;
        } catch (Exception e) {
            log.error("图片上传失败: originalName={}", file.getOriginalFilename(), e);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件上传失败");
        }
    }

    /**
     * 删除对象。对象不存在时不报错（MinIO 删除幂等）。
     */
    public void delete(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectKey)
                    .build());
            log.info("图片删除成功: {}", objectKey);
        } catch (Exception e) {
            log.error("图片删除失败: {}", objectKey, e);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "文件删除失败");
        }
    }

    /**
     * 对象键转对外访问地址，如 {@code /media/2026/12/7f3a1c.webp}。
     */
    public String url(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return null;
        }
        String base = properties.getPublicBaseUrl();
        return base.endsWith("/") ? base + objectKey : base + "/" + objectKey;
    }

    /**
     * 确认 bucket 存在，不存在则创建（仅创建一次）。
     */
    private void ensureBucket() {
        if (bucketChecked) {
            return;
        }
        synchronized (this) {
            if (bucketChecked) {
                return;
            }
            try {
                boolean exists = minioClient.bucketExists(BucketExistsArgs.builder()
                        .bucket(properties.getBucket())
                        .build());
                if (!exists) {
                    minioClient.makeBucket(MakeBucketArgs.builder()
                            .bucket(properties.getBucket())
                            .build());
                    log.info("已自动创建 MinIO bucket: {}", properties.getBucket());
                }
                bucketChecked = true;
            } catch (Exception e) {
                // 不中断上传：交给本次上传的 putObject 暴露真实错误
                log.warn("检查 MinIO bucket 失败: {}", e.toString());
            }
        }
    }

    private String extensionOf(String originalName) {
        if (originalName == null) {
            return "";
        }
        int dot = originalName.lastIndexOf('.');
        if (dot < 0 || dot == originalName.length() - 1) {
            return "";
        }
        return originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
