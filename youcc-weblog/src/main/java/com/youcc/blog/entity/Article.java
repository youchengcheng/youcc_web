package com.youcc.blog.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文章。内容存三份：Markdown 源码、渲染清洗后的 HTML、去标记纯文本。
 */
@Data
@TableName("article")
public class Article implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 文章标题 */
    private String title;

    /** 文章别名，URL 唯一标识 */
    private String slug;

    /** 摘要，为空时前台回退截取正文 */
    private String summary;

    /** Markdown 源码，编辑器回显用 */
    private String contentMd;

    /** 后端渲染并清洗后的 HTML，前台直接输出 */
    private String contentHtml;

    /** 去标记纯文本，供全文检索与命中片段 */
    private String contentPlain;

    /** 封面，形如 /media/2026/12/xxx.webp */
    private String cover;

    /** 所属分类 ID，可空 */
    private Long categoryId;

    /** 状态：0=草稿 1=已发布 */
    private Integer status;

    /** 是否置顶 */
    private Boolean isTop;

    /** 是否首页推荐 */
    private Boolean isFeatured;

    /** 是否允许评论 */
    private Boolean allowComment;

    /** 浏览量 */
    private Long views;

    /** 预估阅读分钟数 */
    private Integer readingTime;

    /** 发布时间，草稿为空 */
    private LocalDateTime publishedAt;

    /** 逻辑删除标记：0=正常 1=已删除 */
    @TableLogic
    private Boolean deleted;

    /** 创建时间，插入时自动填充 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间，插入与更新时自动填充 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
