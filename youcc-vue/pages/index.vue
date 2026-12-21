<template>
  <div class="s-shell">
    <section class="s-masthead">
      <h1 class="s-masthead-title">YouCC<span>Blog</span></h1>
      <div class="s-masthead-side">
        <dl class="s-stat">
          <dt>文章</dt>
          <dd>{{ totalArticles }}</dd>
          <dt>分类</dt>
          <dd>{{ categories?.length ?? 0 }}</dd>
          <dt>标签</dt>
          <dd>{{ tags?.length ?? 0 }}</dd>
          <dt>最近更新</dt>
          <dd>{{ latestLabel }}</dd>
        </dl>
      </div>
    </section>

    <article v-if="lead" class="s-lead">
      <div class="s-lead-meta">
        <time :datetime="isoTime(lead.publishedAt)">{{ formatDate(lead.publishedAt) }}</time>
        <NuxtLink v-if="lead.category" :to="`/categories/${lead.category.slug}`">
          {{ lead.category.name }}
        </NuxtLink>
        <span>{{ lead.readingTime }} 分钟</span>
        <span>{{ lead.views }} 次浏览</span>
      </div>
      <h2 class="s-lead-title">
        <NuxtLink :to="`/articles/${lead.slug}`">{{ lead.title }}</NuxtLink>
      </h2>
      <p v-if="lead.summary" class="s-lead-summary">{{ lead.summary }}</p>
      <div class="s-lead-action">
        <NuxtLink class="s-btn" :to="`/articles/${lead.slug}`">读全文</NuxtLink>
      </div>
    </article>

    <div class="s-columns">
      <section>
        <div class="s-section-head">
          <span>全部文章</span>
          <span class="s-sort">
            <NuxtLink to="/" :aria-current="sort === 'latest' ? 'true' : undefined">最新</NuxtLink>
            <NuxtLink
              :to="{ path: '/', query: { sort: 'hot' } }"
              :aria-current="sort === 'hot' ? 'true' : undefined"
            >
              最热
            </NuxtLink>
          </span>
        </div>

        <template v-if="records.length">
          <ul class="s-list">
            <SiteArticleRow v-for="item in visibleRecords" :key="item.id" :article="item" />
          </ul>
          <SitePageNav :page="page" :total="list?.total ?? 0" :size="pageSize" />
        </template>
        <p v-else class="s-empty">这里还没有已发布的文章。</p>
      </section>

      <aside class="s-aside">
        <section v-if="hot?.length">
          <h2 class="s-aside-title">最热</h2>
          <ul class="s-rank">
            <li v-for="item in hot" :key="item.id">
              <NuxtLink :to="`/articles/${item.slug}`">{{ item.title }}</NuxtLink>
              <span class="s-rank-views">{{ item.views }}</span>
            </li>
          </ul>
        </section>

        <section v-if="categories?.length">
          <h2 class="s-aside-title">分类</h2>
          <ul class="s-cat-list">
            <li v-for="category in categories" :key="category.id">
              <NuxtLink :to="`/categories/${category.slug}`">{{ category.name }}</NuxtLink>
              <span class="s-cat-count">{{ category.articleCount }}</span>
            </li>
          </ul>
        </section>

        <section v-if="tags?.length">
          <h2 class="s-aside-title">标签</h2>
          <div class="s-tag-cloud">
            <NuxtLink
              v-for="tag in tags"
              :key="tag.id"
              :to="`/tags/${tag.slug}`"
              :style="{ fontSize: tagFontSize(tag.articleCount) }"
            >
              {{ tag.name }}<span class="s-tag-count">{{ tag.articleCount }}</span>
            </NuxtLink>
          </div>
        </section>

        <section v-if="recentMonths.length">
          <h2 class="s-aside-title">归档</h2>
          <ul class="s-month-list">
            <li v-for="month in recentMonths" :key="month.key" class="s-month-row">
              <NuxtLink to="/archives">{{ month.label }}</NuxtLink>
              <span class="s-month-count">{{ month.count }} 篇</span>
            </li>
          </ul>
        </section>
      </aside>
    </div>
  </div>
</template>

<script setup lang="ts">
import type { ArchiveYear, ArticleCard, CategoryStat, PageResult, TagStat } from '~/types/api'

/** 首页：报头数据、最新一篇、全部文章、最热、分类、标签、近期归档，全部来自接口 */
const pageSize = 8
const api = useApi()
const route = useRoute()

const page = computed(() => Math.max(1, Math.floor(Number(route.query.page) || 1)))
const sort = computed(() => (route.query.sort === 'hot' ? 'hot' : 'latest'))

const [{ data: list, error }, { data: hot }, { data: categories }, { data: tags }, { data: archives }] =
  await Promise.all([
    useAsyncData(
      'site-home-list',
      () => api.get<PageResult<ArticleCard>>('/articles', { page: page.value, size: pageSize, sort: sort.value }),
      { watch: [page, sort] },
    ),
    useAsyncData('site-home-hot', () => api.get<PageResult<ArticleCard>>('/articles', { page: 1, size: 5, sort: 'hot' })),
    useAsyncData('site-categories', () => api.get<CategoryStat[]>('/categories/list')),
    useAsyncData('site-tags', () => api.get<TagStat[]>('/tags/list')),
    useAsyncData('site-archives', () => api.get<ArchiveYear[]>('/archives')),
  ])

if (error.value) toPageError(error.value)

const totalArticles = computed(() => list.value?.total ?? 0)
const records = computed(() => list.value?.records ?? [])
const lead = computed(() => (page.value === 1 ? records.value[0] : undefined))
const visibleRecords = computed(() => (lead.value ? records.value.slice(1) : records.value))

const latestLabel = computed(() => {
  const latest = archives.value?.[0]?.months?.[0]?.articles?.[0]?.publishedAt
  return formatDate(latest) || '—'
})

const maxTagCount = computed(() => Math.max(1, ...(tags.value ?? []).map((tag) => tag.articleCount)))

function tagFontSize(count: number) {
  return `${(0.8125 + (count / maxTagCount.value) * 0.35).toFixed(3)}rem`
}

/** 归档侧栏：最近 5 个月及每月文章数 */
const recentMonths = computed(() =>
  (archives.value ?? [])
    .flatMap((year) =>
      year.months.map((month) => ({
        key: `${year.year}-${month.month}`,
        label: `${year.year} 年 ${month.month} 月`,
        count: month.articles.length,
      })),
    )
    .slice(0, 5),
)

function isoTime(value: string | null) {
  return value ? `${value.replace(' ', 'T')}Z` : undefined
}

useHead({
  title: 'YouCC Blog',
  meta: [{ name: 'description', content: `YouCC Blog，共 ${totalArticles.value} 篇文章` }],
})
</script>
