import { useAuthStore } from '~/stores/auth'

/**
 * 后台路由守卫（全局，仅对 /admin/** 生效）：
 * - 无令牌访问后台页面 → 跳登录页；
 * - 有令牌但用户信息未加载 → 调 /api/admin/auth/me 校验，401 则清空并跳登录页；
 * - 已登录访问登录页 → 跳文章列表。
 */
export default defineNuxtRouteMiddleware(async (to) => {
  // 后台为 SPA，守卫只在客户端执行
  if (import.meta.server) return
  if (!to.path.startsWith('/admin')) return

  const auth = useAuthStore()
  auth.loadFromStorage()

  if (to.path === '/admin/login') {
    if (auth.token && auth.user) {
      return navigateTo('/admin/articles')
    }
    return
  }

  if (!auth.token) {
    return navigateTo('/admin/login')
  }

  if (!auth.user) {
    try {
      await auth.fetchMe()
    } catch {
      auth.clear()
      return navigateTo('/admin/login')
    }
  }
})
