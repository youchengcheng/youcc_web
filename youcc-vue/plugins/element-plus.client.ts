import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'

/**
 * Element Plus 仅在客户端注册：后台 `/admin/**` 通过 routeRules 降级为 SPA，
 * 公开页不使用组件库，因此无需 SSR 注册与样式注入。
 */
export default defineNuxtPlugin((nuxtApp) => {
  nuxtApp.vueApp.use(ElementPlus, { locale: zhCn })
})
