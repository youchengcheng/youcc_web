import type { ApiResult, PageResult } from '~/types/api'
import { ApiError, toApiError } from '~/utils/api-error'
import { useAuthStore } from '~/stores/auth'

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  body?: unknown
  query?: Record<string, unknown>
}

/**
 * 统一请求封装：
 * - 基础路径 `/api`（开发环境经 Nitro devProxy，生产经 Nginx）；
 * - 自动附带 Bearer 令牌；
 * - 解包统一响应体 `{ code, message, data }`，失败抛出 ApiError；
 * - 已登录请求返回 401/40101 时清理登录状态并跳转登录页。
 *
 * 用法：
 * ```ts
 * const api = useApiFetch()
 * const page = await api.get<PageResult<ArticleAdminCard>>('/admin/articles', { page: 1 })
 * ```
 */
export function useApiFetch() {
  const auth = useAuthStore()

  async function request<T>(url: string, options: RequestOptions = {}): Promise<T> {
    const sentToken = auth.token
    const headers: Record<string, string> = {}
    if (sentToken) {
      headers.Authorization = `Bearer ${sentToken}`
    }
    try {
      const res = await $fetch<ApiResult<T>>(`/api${url}`, {
        method: options.method ?? 'GET',
        body: options.body as Record<string, unknown> | undefined,
        query: options.query,
        headers,
      })
      if (res.code !== 0) {
        throw new ApiError(res.code, res.message)
      }
      return res.data
    } catch (e: any) {
      if (e instanceof ApiError) throw e
      const error = toApiError(e)
      // 携带令牌的请求返回 401：令牌已失效，清理并回登录页
      if ((error.code === 40101 || error.status === 401) && sentToken) {
        auth.clear()
        if (import.meta.client) {
          await navigateTo('/admin/login')
        }
      }
      throw error
    }
  }

  const get = <T>(url: string, query?: Record<string, unknown>) =>
    request<T>(url, { method: 'GET', query })
  const post = <T>(url: string, body?: unknown) => request<T>(url, { method: 'POST', body })
  const put = <T>(url: string, body?: unknown) => request<T>(url, { method: 'PUT', body })
  const del = <T>(url: string) => request<T>(url, { method: 'DELETE' })

  return { request, get, post, put, del }
}

export type { PageResult }
