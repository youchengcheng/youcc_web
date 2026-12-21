<template>
  <div class="s-site">
    <header class="s-head">
      <div class="s-shell s-head-inner">
        <NuxtLink to="/" class="s-brand">
          <span class="s-brand-main">YouCC</span>
          <span class="s-brand-sub">Blog</span>
        </NuxtLink>
        <nav class="s-nav" aria-label="站内导航">
          <NuxtLink to="/">文章</NuxtLink>
          <NuxtLink to="/categories">分类</NuxtLink>
          <NuxtLink to="/tags">标签</NuxtLink>
          <NuxtLink to="/archives">归档</NuxtLink>
        </nav>
      </div>
    </header>

    <main class="s-main">
      <slot />
    </main>

    <footer class="s-foot">
      <div class="s-shell s-foot-inner">
        <span>© {{ year }} YouCC Blog</span>
        <span class="s-foot-links">
          <NuxtLink to="/archives">按时间归档</NuxtLink>
          <NuxtLink to="/admin/login">管理登录</NuxtLink>
        </span>
      </div>
    </footer>
  </div>
</template>

<script setup lang="ts">
/** 前台公开展示布局 */
const year = new Date().getFullYear()
</script>
