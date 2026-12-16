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
 * AI 调用日志（预留，启用 Spring AI 后写入）。
 */
@Data
@TableName("ai_call_log")
public class AiCallLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 调用场景：summarize/suggestTags/polishTitle 等 */
    private String scene;

    /** 模型提供方，如 openai/deepseek */
    private String provider;

    /** 模型名称 */
    private String model;

    /** 输入 token 数 */
    private Integer promptTokens;

    /** 输出 token 数 */
    private Integer completionTokens;

    /** 调用耗时，单位毫秒 */
    private Integer latencyMs;

    /** 调用结果：1=成功 0=失败 */
    private Integer status;

    /** 失败原因 */
    private String errorMsg;

    /** 创建时间，插入时自动填充 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
