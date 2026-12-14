<template>
  <div class="min-h-screen bg-[var(--color-bg)] text-[var(--color-text)]">
    <header class="border-b border-[var(--color-border)]">
      <div class="mx-auto flex max-w-5xl items-center justify-between px-6 py-4">
        <NuxtLink to="/" class="text-lg font-bold text-[var(--color-primary)]">
          YouCC Blog
        </NuxtLink>
        <nav class="text-sm text-[var(--color-muted)]">建设中的个人博客</nav>
      </div>
    </header>

    <main class="mx-auto max-w-5xl px-6 py-10">
      <slot />
    </main>

    <footer class="border-t border-[var(--color-border)] py-6 text-center text-xs text-[var(--color-muted)]">
      © 2026 YouCC
    </footer>
  </div>
</template>
