<template>
  <AdminArticleEditor :article-id="articleId" />
</template>

<script setup lang="ts">
/** 编辑已有文章 */
definePageMeta({ layout: 'admin' })

const route = useRoute()
const articleId = computed(() => {
  const raw = Number(route.params.id)
  return Number.isFinite(raw) && raw > 0 ? raw : 0
})

if (articleId.value === 0) {
  await navigateTo('/admin/articles')
}
</script>
