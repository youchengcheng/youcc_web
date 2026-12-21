<template>
  <div>
    <div class="mb-4 flex items-center justify-between">
      <h2 class="text-lg font-semibold">文章管理</h2>
      <el-button type="primary" @click="router.push('/admin/articles/new')">新建文章</el-button>
    </div>

    <!-- 筛选 -->
    <div class="mb-4 flex flex-wrap items-center gap-3">
      <el-select v-model="filters.status" placeholder="全部状态" clearable class="w-32" @change="onFilterChange">
        <el-option label="草稿" :value="0" />
        <el-option label="已发布" :value="1" />
      </el-select>
      <el-input
        v-model="filters.keyword"
        placeholder="搜索标题或 slug"
        clearable
        class="w-60"
        @keyup.enter="onFilterChange"
        @clear="onFilterChange"
      />
      <el-button @click="onFilterChange">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="标题" min-width="220">
        <template #default="{ row }">
          <div class="flex items-center gap-1">
            <el-tag v-if="row.isTop" size="small" type="danger">顶</el-tag>
            <el-tag v-if="row.isFeatured" size="small" type="warning">荐</el-tag>
            <span class="truncate">{{ row.title }}</span>
          </div>
          <div class="text-xs text-[var(--color-muted)]">/post/{{ row.slug }}</div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
            {{ row.status === 1 ? '已发布' : '草稿' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="分类" width="110">
        <template #default="{ row }">{{ row.category?.name ?? '—' }}</template>
      </el-table-column>
      <el-table-column label="标签" min-width="140">
        <template #default="{ row }">
          <el-tag v-for="t in row.tags" :key="t.id" size="small" class="mr-1 mb-1">{{ t.name }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="views" label="浏览" width="80" />
      <el-table-column label="发布时间" width="170">
        <template #default="{ row }">{{ row.publishedAt ?? '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="210" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/admin/articles/${row.id}`)">编辑</el-button>
          <el-button v-if="row.status === 1" link type="warning" @click="onTogglePublish(row, 0)">撤回</el-button>
          <el-button v-else link type="success" @click="onTogglePublish(row, 1)">发布</el-button>
          <el-button link @click="onToggleTop(row)">{{ row.isTop ? '取消置顶' : '置顶' }}</el-button>
          <el-button link type="danger" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="mt-4 flex justify-end">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @current-change="load"
        @size-change="onSizeChange"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ElMessage, ElMessageBox } from 'element-plus'
import type { ArticleAdminCard, PageResult } from '~/types/api'
import { ApiError } from '~/utils/api-error'

definePageMeta({ layout: 'admin' })

const api = useApiFetch()
const router = useRouter()

const loading = ref(false)
const rows = ref<ArticleAdminCard[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const filters = reactive<{ status: number | null; keyword: string }>({ status: null, keyword: '' })

async function load() {
  loading.value = true
  try {
    const query: Record<string, unknown> = { page: page.value, size: size.value }
    if (filters.status !== null && filters.status !== undefined && (filters.status as unknown) !== '') {
      query.status = filters.status
    }
    if (filters.keyword.trim()) query.keyword = filters.keyword.trim()
    const data = await api.get<PageResult<ArticleAdminCard>>('/admin/articles', query)
    rows.value = data.records
    total.value = data.total
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '加载文章列表失败')
  } finally {
    loading.value = false
  }
}

function onFilterChange() {
  page.value = 1
  load()
}

function onSizeChange() {
  page.value = 1
  load()
}

async function onTogglePublish(row: ArticleAdminCard, target: number) {
  try {
    if (target === 0) {
      await ElMessageBox.confirm(`确定撤回「${row.title}」吗？撤回后前台不可见。`, '撤回确认', {
        type: 'warning',
      })
    }
    if (target === 1) {
      await api.put(`/admin/articles/${row.id}/publish`)
      ElMessage.success('已发布')
    } else {
      await api.put(`/admin/articles/${row.id}/unpublish`)
      ElMessage.success('已撤回为草稿')
    }
    await load()
  } catch (e: any) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error(e instanceof ApiError ? e.message : '操作失败')
    }
  }
}

async function onToggleTop(row: ArticleAdminCard) {
  try {
    await api.put(`/admin/articles/${row.id}/top`, { isTop: !row.isTop })
    ElMessage.success(row.isTop ? '已取消置顶' : '已置顶')
    await load()
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '操作失败')
  }
}

async function onDelete(row: ArticleAdminCard) {
  try {
    await ElMessageBox.confirm(`确定删除「${row.title}」吗？`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await api.del(`/admin/articles/${row.id}`)
    ElMessage.success('已删除')
    await load()
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '删除失败')
  }
}

onMounted(load)
</script>
