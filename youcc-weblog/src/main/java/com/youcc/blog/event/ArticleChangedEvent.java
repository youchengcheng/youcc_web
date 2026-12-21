package com.youcc.blog.event;

/**
 * 文章变更事件。
 * <p>
 * 业务写操作（新建/更新/发布/撤回/置顶/删除）在事务内发布本事件；
 * 监听方（M4 搜索索引同步、M5 缓存组失效）使用 {@code @TransactionalEventListener(phase = AFTER_COMMIT)}
 * 在事务提交后处理，避免外部依赖失败拖累数据库事务（ARCHITECTURE.md ADR-004）。
 *
 * @param articleId 文章 ID
 * @param slug      当前文章别名（删除时仍为被删文章的 slug）
 * @param oldSlug   更新前的 slug（仅更新且 slug 变化时有值，供索引同步删除旧文档）
 * @param action    变更类型
 */
public record ArticleChangedEvent(Long articleId, String slug, String oldSlug, Action action) {

    /** 变更类型 */
    public enum Action {
        /** 新建文章（草稿或已发布） */
        CREATED,
        /** 更新文章（全量覆盖） */
        UPDATED,
        /** 发布 */
        PUBLISHED,
        /** 撤回为草稿 */
        UNPUBLISHED,
        /** 置顶状态变更 */
        TOP_CHANGED,
        /** 逻辑删除 */
        DELETED
    }
}
