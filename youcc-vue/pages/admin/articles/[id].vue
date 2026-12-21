<template>
  <AdminArticleEditor :article-id="articleId" />
</template>

<script setup lang="ts">
definePageMeta({ layout: 'admin' })

const route = useRoute()
// 路由参数是字符串，转为数字；非法则回列表
const articleId = computed(() => {
  const raw = Number(route.params.id)
  return Number.isFinite(raw) && raw > 0 ? raw : 0
})

if (articleId.value === 0) {
  await navigateTo('/admin/articles')
}
</script>
