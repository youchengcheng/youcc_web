/**
 * 后端接口契约（与 docs/API.md 对齐）。
 * 统一响应体：code=200 表示成功，失败时为业务错误码（如 40401、40001）。
 */

export interface ApiEnvelope<T> {
  code: number
  message: string
  data: T
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export interface UserBrief {
  id: number
  username: string
  nickname: string
  avatar: string | null
}

export interface LoginResult {
  token: string
  expiresAt: string
  user: UserBrief
}

export interface CategoryBrief {
  id: number
  name: string
  slug: string
}

export interface TagBrief {
  id: number
  name: string
  slug: string
}

// ==================== 前台 ====================

export interface ArticleCard {
  id: number
  title: string
  slug: string
  summary: string | null
  cover: string | null
  category: CategoryBrief | null
  tags: TagBrief[]
  views: number
  readingTime: number
  isTop: boolean
  isFeatured: boolean
  /** UTC，形如 2026-12-10 08:00:00 */
  publishedAt: string | null
}

export interface ArticleNeighbor {
  slug: string
  title: string
}

export interface ArticleDetail extends ArticleCard {
  contentHtml: string
  allowComment: boolean
  prev: ArticleNeighbor | null
  next: ArticleNeighbor | null
  related: ArticleNeighbor[]
}

export interface CategoryStat {
  id: number
  name: string
  slug: string
  description: string | null
  articleCount: number
}

export interface TagStat {
  id: number
  name: string
  slug: string
  articleCount: number
}

export interface ArchiveArticle {
  id: number
  title: string
  slug: string
  publishedAt: string
}

export interface ArchiveMonth {
  month: number
  articles: ArchiveArticle[]
}

export interface ArchiveYear {
  year: number
  months: ArchiveMonth[]
}

// ==================== 管理端 ====================

export interface CategoryDto extends CategoryBrief {
  description: string | null
  sort: number
  articleCount: number
  createdAt: string
  updatedAt: string
}

export interface CategorySavePayload {
  name: string
  slug: string
  description: string | null
  sort: number
}

export interface TagDto extends TagBrief {
  articleCount: number
  createdAt: string
}

export interface TagSavePayload {
  name: string
  slug: string
}

export interface ArticleAdminCard {
  id: number
  title: string
  slug: string
  summary: string | null
  cover: string | null
  category: CategoryBrief | null
  tags: TagBrief[]
  views: number
  readingTime: number
  isTop: boolean
  isFeatured: boolean
  publishedAt: string | null
  status: number
  deleted: boolean
}

export interface ArticleAdminDetail {
  id: number
  title: string
  slug: string
  summary: string | null
  contentMd: string
  contentHtml: string
  cover: string | null
  categoryId: number | null
  category: CategoryBrief | null
  tagIds: number[]
  tags: TagBrief[]
  status: number
  allowComment: boolean
  isTop: boolean
  isFeatured: boolean
  views: number
  readingTime: number
  publishedAt: string | null
  createdAt: string
  updatedAt: string
}

export interface ArticleSavePayload {
  title: string
  slug: string
  summary: string | null
  contentMd: string
  cover: string | null
  categoryId: number | null
  tagIds: number[]
  allowComment: boolean
  isTop: boolean
  isFeatured: boolean
  status: number
}

export interface ArticleDraftPayload {
  title?: string
  contentMd?: string
  summary?: string
  cover?: string
  categoryId?: number
  tagIds?: number[]
}

export interface DraftSaved {
  savedAt: string
}

export interface SlugAvailable {
  available: boolean
  suggested: string | null
}

export interface ChangePasswordPayload {
  oldPassword: string
  newPassword: string
}

export interface ArticleTopPayload {
  isTop: boolean
}
