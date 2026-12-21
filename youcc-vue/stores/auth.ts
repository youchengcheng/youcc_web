import type { ApiResult, LoginResult, UserBrief } from '~/types/api'
import { ApiError, toApiError } from '~/utils/api-error'

/** localStorage 中保存令牌的键名 */
const TOKEN_KEY = 'youcc_admin_token'

/**
 * 后台认证状态：令牌存 localStorage，请求携带 Authorization: Bearer <token>。
 */
export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(null)
  const user = ref<UserBrief | null>(null)

  /** 从 localStorage 读取令牌（客户端初始化时调用） */
  function loadFromStorage() {
    if (!import.meta.client) return
    token.value = localStorage.getItem(TOKEN_KEY)
  }

  function setToken(value: string) {
    token.value = value
    if (import.meta.client) localStorage.setItem(TOKEN_KEY, value)
  }

  /** 清空本地登录状态（不调后端） */
  function clear() {
    token.value = null
    user.value = null
    if (import.meta.client) localStorage.removeItem(TOKEN_KEY)
  }

  /** 登录：成功后保存令牌与用户信息 */
  async function login(username: string, password: string): Promise<LoginResult> {
    try {
      const res = await $fetch<ApiResult<LoginResult>>('/api/admin/auth/login', {
        method: 'POST',
        body: { username, password },
      })
      if (res.code !== 0) {
        throw new ApiError(res.code, res.message)
      }
      setToken(res.data.token)
      user.value = res.data.user
      return res.data
    } catch (e: any) {
      if (e instanceof ApiError) throw e
      throw toApiError(e)
    }
  }

  /** 拉取当前登录用户；令牌无效时抛错（由调用方决定是否清理） */
  async function fetchMe(): Promise<UserBrief> {
    if (!token.value) {
      throw new ApiError(40101, '未登录', 401)
    }
    try {
      const res = await $fetch<ApiResult<UserBrief>>('/api/admin/auth/me', {
        headers: { Authorization: `Bearer ${token.value}` },
      })
      if (res.code !== 0) {
        throw new ApiError(res.code, res.message)
      }
      user.value = res.data
      return res.data
    } catch (e: any) {
      if (e instanceof ApiError) throw e
      throw toApiError(e)
    }
  }

  /** 登出：通知后端吊销令牌，并清空本地状态 */
  async function logout() {
    if (token.value) {
      try {
        await $fetch('/api/admin/auth/logout', {
          method: 'POST',
          headers: { Authorization: `Bearer ${token.value}` },
        })
      } catch {
        // 后端不可达也继续清空本地状态
      }
    }
    clear()
  }

  return { token, user, loadFromStorage, setToken, clear, login, fetchMe, logout }
})
