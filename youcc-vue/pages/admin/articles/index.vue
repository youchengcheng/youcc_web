<template>
  <div>
    <div class="a-page-head">
      <div>
        <h1 class="a-page-title">文章</h1>
        <p class="a-page-note">共 {{ total }} 篇（含草稿）</p>
      </div>
      <el-button type="primary" @click="router.push('/admin/articles/new')">新建文章</el-button>
    </div>

    <div class="a-filters">
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 8rem" @change="onFilterChange">
        <el-option label="草稿" :value="0" />
        <el-option label="已发布" :value="1" />
      </el-select>
      <el-input
        v-model="keyword"
        placeholder="搜索标题或别名"
        clearable
        style="width: 15rem"
        @keyup.enter="onFilterChange"
        @clear="onFilterChange"
      />
      <el-button @click="onFilterChange">查询</el-button>
    </div>

    <el-table v-loading="loading" :data="rows">
      <el-table-column prop="id" label="ID" width="64" />
      <el-table-column label="标题" min-width="260">
        <template #default="{ row }">
          <div class="a-title-cell">
            <span v-if="row.isTop" class="a-flag">置顶</span>
            <span v-if="row.isFeatured" class="a-flag">推荐</span>
            <span>{{ row.title }}</span>
          </div>
          <div class="a-page-note">/articles/{{ row.slug }}</div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="86">
        <template #default="{ row }">
          <span :class="row.status === 1 ? 'a-status-on' : 'a-status-off'">
            {{ row.status === 1 ? '已发布' : '草稿' }}
          </span>
        </template>
      </el-table-column>
      <el-table-column label="分类" width="110">
        <template #default="{ row }">{{ row.category?.name ?? '—' }}</template>
      </el-table-column>
      <el-table-column label="标签" min-width="150">
        <template #default="{ row }">
          <span v-if="!row.tags?.length" class="a-page-note">—</span>
          <span v-for="tag in row.tags" :key="tag.id" class="a-flag">{{ tag.name }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="views" label="浏览" width="76" />
      <el-table-column label="发布时间" width="160">
        <template #default="{ row }">{{ formatDateTime(row.publishedAt) || '—' }}</template>
      </el-table-column>
      <el-table-column label="操作" width="250" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="router.push(`/admin/articles/${row.id}`)">编辑</el-button>
          <el-button v-if="row.status === 1" link @click="onTogglePublish(row, 0)">撤回</el-button>
          <el-button v-else link @click="onTogglePublish(row, 1)">发布</el-button>
          <el-button link @click="onToggleTop(row)">{{ row.isTop ? '取消置顶' : '置顶' }}</el-button>
          <el-button link type="danger" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="a-pager">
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

/** 文章管理：筛选、分页、发布/撤回、置顶、删除 */
definePageMeta({ layout: 'admin' })

const api = useApi()
const router = useRouter()

const loading = ref(false)
const rows = ref<ArticleAdminCard[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const status = ref<number | null>(null)
const keyword = ref('')

async function load() {
  loading.value = true
  try {
    const query: Record<string, unknown> = { page: page.value, size: size.value }
    if (status.value !== null && status.value !== undefined && (status.value as unknown) !== '') {
      query.status = status.value
    }
    if (keyword.value.trim()) query.keyword = keyword.value.trim()
    const data = await api.get<PageResult<ArticleAdminCard>>('/admin/articles', query)
    rows.value = data.records
    total.value = data.total
  } catch (e: any) {
    ElMessage.error(e?.message || '加载文章列表失败')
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
      await ElMessageBox.confirm(`撤回「${row.title}」后前台不可见。`, '撤回确认', { type: 'warning' })
      await api.put(`/admin/articles/${row.id}/unpublish`)
      ElMessage.success('已撤回为草稿')
    } else {
      await api.put(`/admin/articles/${row.id}/publish`)
      ElMessage.success('已发布')
    }
    await load()
  } catch (e: any) {
    if (e !== 'cancel' && e !== 'close') {
      ElMessage.error(e?.message || '操作失败')
    }
  }
}

async function onToggleTop(row: ArticleAdminCard) {
  try {
    await api.put(`/admin/articles/${row.id}/top`, { isTop: !row.isTop })
    ElMessage.success(row.isTop ? '已取消置顶' : '已置顶')
    await load()
  } catch (e: any) {
    ElMessage.error(e?.message || '操作失败')
  }
}

async function onDelete(row: ArticleAdminCard) {
  try {
    await ElMessageBox.confirm(`删除「${row.title}」后不可恢复。`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await api.del(`/admin/articles/${row.id}`)
    ElMessage.success('已删除')
    await load()
  } catch (e: any) {
    ElMessage.error(e?.message || '删除失败')
  }
}

onMounted(load)
</script>
