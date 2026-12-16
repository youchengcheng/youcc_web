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
 * 评论。邮箱与 IP 不对外返回，由 DTO 层剔除。
 */
@Data
@TableName("comment")
public class Comment implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属文章 ID */
    private Long articleId;

    /** 父评论 ID，0=顶级评论 */
    private Long parentId;

    /** 评论人昵称 */
    private String nickname;

    /** 评论人邮箱，不对外展示 */
    private String email;

    /** 评论人网站地址，可空 */
    private String website;

    /** 评论内容 */
    private String content;

    /** 状态：0=已隐藏 1=正常 */
    private Integer status;

    /** 评论人 IP */
    private String ip;

    /** 评论人浏览器 UA */
    private String userAgent;

    /** 创建时间，插入时自动填充 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
