package com.youcc.blog.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 每日 UV 去重记录。联合主键（stat_date, ip_hash），仅存 IP 的 SHA-256 哈希。
 * 不支持按单主键的 BaseMapper 操作，查询与写入走自定义 Mapper。
 */
@Data
@TableName("visit_uv")
public class VisitUv implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 统计日期 */
    private LocalDate statDate;

    /** 访问者 IP 哈希，SHA-256(IP + salt) */
    private String ipHash;

    /** 首次访问时间，插入时自动填充 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
