package com.youcc.blog.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 文章-标签关联。联合主键（article_id, tag_id），仅用于关联查询与批量写入，
 * 不支持按单主键的 BaseMapper 操作。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("article_tag")
public class ArticleTag implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 文章 ID */
    private Long articleId;

    /** 标签 ID */
    private Long tagId;

    /** 构造关联对象 */
    public static ArticleTag of(Long articleId, Long tagId) {
        ArticleTag link = new ArticleTag();
        link.setArticleId(articleId);
        link.setTagId(tagId);
        return link;
    }
}
