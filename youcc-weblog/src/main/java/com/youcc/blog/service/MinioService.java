package com.youcc.blog.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * 文件存储服务接口。
 * <p>
 * 约定：数据库只存对象键（如 {@code 2026/12/7f3a1c.webp}），
 * 对外 URL 由存储服务拼出，当前实现为 MinIO + Nginx 反代。
 */
public interface MinioService {

    /**
     * 上传图片，返回对象键。服务端重命名为 UUID，不保留原始文件名。
     *
     * @param file 上传的文件
     * @return 对象键，如 {@code 2026/12/7f3a1c9b2d.webp}
     */
    String upload(MultipartFile file);

    /**
     * 删除对象（幂等）。
     */
    void delete(String objectKey);

    /**
     * 对象键转对外访问地址，如 {@code /media/2026/12/7f3a1c.webp}。
     */
    String url(String objectKey);
}
