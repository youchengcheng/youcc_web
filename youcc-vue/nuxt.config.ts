import tailwindcss from '@tailwindcss/vite'

// 后端地址：SSR 直连与 /api 转发共用
const apiBaseServer = process.env.NUXT_API_BASE_SERVER || 'http://localhost:8080'

export default defineNuxtConfig({
  compatibilityDate: '2025-01-01',
  devtools: { enabled: true },

  modules: ['@pinia/nuxt'],

  css: [
    '~/assets/css/main.css',
    // md-editor-v3 样式（Element Plus 样式在 plugins/element-plus.client.ts 中引入）
    'md-editor-v3/lib/style.css',
  ],

  vite: {
    plugins: [tailwindcss()],
  },

  runtimeConfig: {
    // 仅服务端可用：SSR 时访问后端的内网地址
    apiBaseServer,
    public: {
      // 客户端可用的公开配置
      apiBase: '/api',
      siteUrl: process.env.NUXT_PUBLIC_SITE_URL || 'http://localhost:3000',
    },
  },

  routeRules: {
    // 后台不需要 SEO，降级为纯 SPA
    '/admin/**': { ssr: false },
    // 浏览器端 /api 原样转发给后端（保留 /api 前缀，dev 与自托管均可）
    // 生产若由 Nginx 处理 /api，此处不会命中，不影响现有部署
    '/api/**': { proxy: `${apiBaseServer}/api/**` },
  },
})
