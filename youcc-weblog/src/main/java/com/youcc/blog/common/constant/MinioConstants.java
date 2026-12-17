package com.youcc.blog.common.constant;

import java.time.format.DateTimeFormatter;
import java.util.Set;

/**
 * MinIO 文件存储相关常量。
 */
public final class MinioConstants {

    /** 允许上传的图片扩展名（小写） */
    public static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");

    /** 对象键按年月分目录：yyyy/MM */
    public static final DateTimeFormatter MONTH_DIR = DateTimeFormatter.ofPattern("yyyy/MM");

    private MinioConstants() {
    }
}
