/**
 * 后端接口通用类型（与 docs/API.md 对齐）。
 */

/** 统一响应体 */
export interface ApiResult<T> {
  code: number
  message: string
  data: T
}

/** 分页数据 */
export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

/** 用户简要信息 */
export interface UserBrief {
  id: number
  username: string
  nickname: string
  avatar: string | null
}

/** 登录响应 */
export interface LoginResult {
  token: string
  expiresAt: string
  user: UserBrief
}

/** 分类简要信息 */
export interface CategoryBrief {
  id: number
  name: string
  slug: string
}

/** 标签简要信息 */
export interface TagBrief {
  id: number
  name: string
  slug: string
}

/** 分类（管理端） */
export interface CategoryDto extends CategoryBrief {
  description: string | null
  sort: number
  articleCount: number
  createdAt: string
  updatedAt: string
}

/** 分类新增/更新请求 */
export interface CategorySavePayload {
  name: string
  slug: string
  description: string | null
  sort: number
}

/** 标签（管理端） */
export interface TagDto extends TagBrief {
  articleCount: number
  createdAt: string
}

/** 标签新增/更新请求 */
export interface TagSavePayload {
  name: string
  slug: string
}

/** 文章卡片（管理端列表） */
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

/** 文章编辑详情（管理端） */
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

/** 文章新建/更新请求 */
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

/** 草稿自动保存请求 */
export interface ArticleDraftPayload {
  title?: string
  contentMd?: string
  summary?: string
  cover?: string
  categoryId?: number
  tagIds?: number[]
}

/** 草稿自动保存响应 */
export interface DraftSaved {
  savedAt: string
}

/** slug 可用性检查响应 */
export interface SlugAvailable {
  available: boolean
  suggested: string | null
}

/** 修改密码请求 */
export interface ChangePasswordPayload {
  oldPassword: string
  newPassword: string
}
