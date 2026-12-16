package com.youcc.blog.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 图片附件，对应 MinIO 中的一个对象。只存对象键，URL 由配置的域名拼出。
 */
@Data
@TableName("attachment")
public class Attachment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** MinIO 对象键，形如 2026/12/uuid.webp */
    private String objectKey;

    /** 上传时的原始文件名 */
    private String originalName;

    /** 文件大小，单位字节 */
    private Long size;

    /** 文件 MIME 类型，如 image/webp */
    private String mimeType;

    /** 创建时间，插入时自动填充 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
