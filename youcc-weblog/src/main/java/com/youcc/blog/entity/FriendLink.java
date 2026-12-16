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
 * 友链。
 */
@Data
@TableName("friend_link")
public class FriendLink implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 站点名称 */
    private String name;

    /** 站点地址 */
    private String url;

    /** 站点头像/图标 */
    private String avatar;

    /** 站点描述 */
    private String description;

    /** 排序值，越小越靠前 */
    private Integer sort;

    /** 是否展示：0=隐藏 1=显示 */
    private Boolean visible;

    /** 创建时间，插入时自动填充 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
