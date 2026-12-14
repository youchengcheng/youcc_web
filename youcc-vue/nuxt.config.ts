import tailwindcss from '@tailwindcss/vite'

export default defineNuxtConfig({
  compatibilityDate: '2025-01-01',
  devtools: { enabled: true },

  css: ['~/assets/css/main.css'],

  vite: {
    plugins: [tailwindcss()],
  },

  runtimeConfig: {
    // 仅服务端可用：SSR 时访问后端的内网地址
    apiBaseServer: process.env.NUXT_API_BASE_SERVER || 'http://localhost:8080',
    public: {
      // 客户端可用的公开配置
      apiBase: '/api',
      siteUrl: process.env.NUXT_PUBLIC_SITE_URL || 'http://localhost:3000',
    },
  },

  routeRules: {
    // 后台不需要 SEO，降级为纯 SPA
    '/admin/**': { ssr: false },
  },

  nitro: {
    devProxy: {
      // 开发环境将 /api 代理到本地后端，开发/生产均无需 CORS
      '/api': {
        target: process.env.NUXT_API_BASE_SERVER || 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
