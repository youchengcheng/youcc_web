/**
 * 后台路由守卫（仅客户端，后台为 SPA）：
 * - 无令牌访问后台 → 登录页；
 * - 有令牌但未加载用户 → 校验一次，失败清空令牌回登录页；
 * - 已登录访问登录页 → 文章列表。
 */
export default defineNuxtRouteMiddleware(async (to) => {
  if (import.meta.server) return
  if (!to.path.startsWith('/admin')) return

  const auth = useAuth()
  auth.restore()

  if (to.path === '/admin/login') {
    if (getAuthToken() && auth.user.value) {
      return navigateTo('/admin/articles')
    }
    return
  }

  if (!getAuthToken()) {
    return navigateTo('/admin/login')
  }

  if (!auth.user.value) {
    try {
      await auth.fetchMe()
    } catch {
      auth.clear()
      return navigateTo('/admin/login')
    }
  }
})
