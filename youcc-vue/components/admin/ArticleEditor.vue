<template>
  <div v-loading="loading" class="space-y-4">
    <!-- 顶部操作栏 -->
    <div class="flex items-center justify-between">
      <div class="flex items-center gap-2">
        <el-button @click="goBack">返回列表</el-button>
        <span v-if="articleId" class="text-xs text-[var(--color-muted)]">
          {{ saveStateText }}
        </span>
      </div>
      <div class="flex items-center gap-2">
        <el-button :loading="saving" @click="onSave(0)">存为草稿</el-button>
        <el-button v-if="status === 1" type="warning" :loading="saving" @click="onUnpublish">撤回</el-button>
        <el-button type="primary" :loading="saving" @click="onSave(1)">
          {{ status === 1 ? '更新并发布' : '保存并发布' }}
        </el-button>
      </div>
    </div>

    <!-- 标题与 slug -->
    <div class="space-y-2">
      <el-input v-model="form.title" placeholder="文章标题" maxlength="200" size="large" />
      <div class="flex items-center gap-2">
        <el-input
          v-model="form.slug"
          placeholder="文章别名（留空自动按标题生成拼音）"
          maxlength="200"
          class="max-w-md"
        >
          <template #prepend>/post/</template>
        </el-input>
        <el-button :loading="checkingSlug" @click="checkSlug">检查可用性</el-button>
        <span v-if="slugResult" class="text-sm" :class="slugResult.available ? 'text-green-600' : 'text-red-500'">
          {{ slugResult.available ? '可用' : '已被占用' }}
          <template v-if="slugResult.suggested">
            ，建议：
            <el-button link type="primary" @click="applySuggestedSlug">{{ slugResult.suggested }}</el-button>
          </template>
        </span>
      </div>
    </div>

    <!-- 正文编辑 -->
    <ClientOnly>
      <MdEditor v-model="form.contentMd" style="height: 560px" :preview="true" />
      <template #fallback>
        <div class="flex h-[560px] items-center justify-center border border-[var(--color-border)]">
          编辑器加载中…
        </div>
      </template>
    </ClientOnly>

    <!-- 元数据 -->
    <el-form label-width="80px" class="rounded border border-[var(--color-border)] p-4">
      <el-form-item label="摘要">
        <el-input
          v-model="form.summary"
          type="textarea"
          :rows="2"
          maxlength="500"
          show-word-limit
          placeholder="留空时后台取正文前 120 字自动生成"
        />
      </el-form-item>
      <el-form-item label="封面">
        <el-input v-model="form.cover" maxlength="500" placeholder="/media/2026/12/xxx.webp（图片上传 M5 接入）" />
      </el-form-item>
      <el-form-item label="分类">
        <el-select v-model="form.categoryId" clearable placeholder="选择分类（可空）" class="w-64">
          <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="标签">
        <el-select
          v-model="selectedTagValues"
          multiple
          filterable
          allow-create
          default-first-option
          placeholder="选择或输入标签名快速新建"
          class="w-full max-w-2xl"
          :loading="tagCreating"
          @change="onTagsChange"
        >
          <el-option v-for="t in tags" :key="t.id" :label="t.name" :value="t.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="选项">
        <div class="flex flex-wrap items-center gap-6">
          <el-checkbox v-model="form.allowComment">允许评论</el-checkbox>
          <el-checkbox v-model="form.isTop">置顶</el-checkbox>
          <el-checkbox v-model="form.isFeatured">首页推荐</el-checkbox>
        </div>
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup lang="ts">
import { ElMessage, ElMessageBox } from 'element-plus'
import { MdEditor } from 'md-editor-v3'
import type {
  ArticleAdminDetail,
  ArticleDraftPayload,
  ArticleSavePayload,
  CategoryDto,
  DraftSaved,
  SlugAvailable,
  TagDto,
} from '~/types/api'
import { ApiError } from '~/utils/api-error'

const props = defineProps<{ articleId?: number }>()

const api = useApiFetch()
const router = useRouter()

const loading = ref(false)
const saving = ref(false)
const status = ref(0)

const form = reactive({
  title: '',
  slug: '',
  summary: '',
  contentMd: '',
  cover: '',
  categoryId: null as number | null,
  tagIds: [] as number[],
  allowComment: true,
  isTop: false,
  isFeatured: false,
})

const categories = ref<CategoryDto[]>([])
const tags = ref<TagDto[]>([])

/** 标签选择框的绑定值：数字为已有标签 id，字符串为新输入的名称 */
const selectedTagValues = ref<Array<number | string>>([])
const tagCreating = ref(false)

// ---------- 初始化 ----------
async function loadMeta() {
  try {
    const [c, t] = await Promise.all([
      api.get<CategoryDto[]>('/admin/categories/list'),
      api.get<TagDto[]>('/admin/tags/list'),
    ])
    categories.value = c
    tags.value = t
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '加载分类/标签失败')
  }
}

async function loadArticle(id: number) {
  loading.value = true
  try {
    const detail = await api.get<ArticleAdminDetail>(`/admin/articles/${id}`)
    form.title = detail.title
    form.slug = detail.slug
    form.summary = detail.summary ?? ''
    form.contentMd = detail.contentMd
    form.cover = detail.cover ?? ''
    form.categoryId = detail.categoryId
    form.tagIds = detail.tagIds
    selectedTagValues.value = [...detail.tagIds]
    form.allowComment = detail.allowComment
    form.isTop = detail.isTop
    form.isFeatured = detail.isFeatured
    status.value = detail.status
    // 恢复本地草稿提示（若本地草稿比服务端更新）
    await promptLocalDraft(id, detail.updatedAt)
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '加载文章失败')
  } finally {
    loading.value = false
  }
}

// ---------- 分类/标签 ----------
async function onTagsChange(values: Array<number | string>) {
  // 允许即时新建：字符串项调用创建接口换成 id
  const strings = values.filter((v): v is string => typeof v === 'string')
  if (strings.length === 0) {
    form.tagIds = values.filter((v): v is number => typeof v === 'number')
    return
  }
  tagCreating.value = true
  try {
    const created: number[] = []
    for (const raw of strings) {
      const name = raw.trim()
      if (!name) continue
      try {
        const tag = await api.post<TagDto>('/admin/tags/create', {
          name,
          slug: await suggestTagSlug(name),
        })
        tags.value.push(tag)
        created.push(tag.id)
      } catch (e: any) {
        ElMessage.warning(`标签「${name}」创建失败：${e instanceof ApiError ? e.message : ''}`)
      }
    }
    form.tagIds = [...values.filter((v): v is number => typeof v === 'number'), ...created]
    selectedTagValues.value = [...form.tagIds]
  } finally {
    tagCreating.value = false
  }
}

/** 标签名转 slug：非小写字母数字压成 -；结果为空时用随机后缀 */
function suggestTagSlug(name: string): string {
  const slug = name
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 100)
  if (slug) return slug
  return `tag-${Date.now().toString(36)}`
}

// ---------- slug 检查 ----------
const checkingSlug = ref(false)
const slugResult = ref<SlugAvailable | null>(null)

async function checkSlug() {
  if (!form.slug.trim()) {
    ElMessage.info('请先输入 slug，留空保存时会自动生成')
    return
  }
  checkingSlug.value = true
  try {
    slugResult.value = await api.get<SlugAvailable>('/admin/articles/slug-available', {
      slug: form.slug.trim(),
      suggest: 1,
    })
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '检查失败')
  } finally {
    checkingSlug.value = false
  }
}

function applySuggestedSlug() {
  if (slugResult.value?.suggested) {
    form.slug = slugResult.value.suggested
    slugResult.value = null
  }
}

// ---------- 保存 ----------
function buildPayload(targetStatus: number): ArticleSavePayload {
  return {
    title: form.title.trim(),
    slug: form.slug.trim(),
    summary: form.summary.trim() ? form.summary.trim() : null,
    contentMd: form.contentMd,
    cover: form.cover.trim() ? form.cover.trim() : null,
    categoryId: form.categoryId ? Number(form.categoryId) : null,
    tagIds: form.tagIds,
    allowComment: form.allowComment,
    isTop: form.isTop,
    isFeatured: form.isFeatured,
    status: targetStatus,
  }
}

async function onSave(targetStatus: number) {
  if (!form.title.trim()) {
    ElMessage.warning('请输入文章标题')
    return
  }
  saving.value = true
  try {
    const payload = buildPayload(targetStatus)
    if (props.articleId) {
      await api.put<ArticleAdminDetail>(`/admin/articles/${props.articleId}`, payload)
      status.value = targetStatus
      // 手动保存成功后同步快照，避免离开页面时误提示「未保存」
      lastSavedSnapshot = snapshot()
      clearLocalDraft()
      ElMessage.success(targetStatus === 1 ? '已更新并发布' : '已保存')
    } else {
      const created = await api.post<ArticleAdminDetail>('/admin/articles', payload)
      ElMessage.success(targetStatus === 1 ? '已创建并发布' : '已创建草稿')
      // 创建后进入编辑页，后续才能使用自动保存草稿
      await router.replace(`/admin/articles/${created.id}`)
    }
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '保存失败')
  } finally {
    saving.value = false
  }
}

async function onUnpublish() {
  if (!props.articleId) return
  try {
    await ElMessageBox.confirm('撤回后文章将变为草稿，前台不可见。', '撤回确认', { type: 'warning' })
  } catch {
    return
  }
  saving.value = true
  try {
    await api.put(`/admin/articles/${props.articleId}/unpublish`)
    status.value = 0
    ElMessage.success('已撤回为草稿')
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '撤回失败')
  } finally {
    saving.value = false
  }
}

function goBack() {
  router.push('/admin/articles')
}

// ---------- 草稿自动保存（30s 防抖 + localStorage 10s 兜底） ----------
const AUTOSAVE_DELAY = 30_000
const LOCAL_DRAFT_INTERVAL = 10_000
const saveStateText = ref('')
let autosaveTimer: ReturnType<typeof setTimeout> | null = null
let localDraftTimer: ReturnType<typeof setInterval> | null = null
let lastSavedSnapshot = ''

function localDraftKey(id: number) {
  return `youcc_article_draft_${id}`
}

function buildDraftPayload(): ArticleDraftPayload {
  return {
    title: form.title,
    contentMd: form.contentMd,
    summary: form.summary,
    cover: form.cover,
    categoryId: form.categoryId ? Number(form.categoryId) : undefined,
    tagIds: form.tagIds,
  }
}

function snapshot() {
  return JSON.stringify(buildDraftPayload())
}

/** 变更后 30s 防抖调用草稿保存接口 */
function scheduleAutosave() {
  if (!props.articleId) return
  if (autosaveTimer) clearTimeout(autosaveTimer)
  autosaveTimer = setTimeout(autoSaveDraft, AUTOSAVE_DELAY)
}

async function autoSaveDraft() {
  if (!props.articleId) return
  const snap = snapshot()
  if (snap === lastSavedSnapshot) return
  try {
    const res = await api.put<DraftSaved>(`/admin/articles/${props.articleId}/draft`, buildDraftPayload())
    lastSavedSnapshot = snap
    saveStateText.value = `草稿已自动保存 ${res.savedAt}`
  } catch {
    // 自动保存失败不打断编辑，localStorage 兜底已在写入
    saveStateText.value = '自动保存失败，已写入本地草稿'
  }
}

/** 每 10s 写 localStorage */
function writeLocalDraft() {
  if (!props.articleId) return
  if (import.meta.client) {
    localStorage.setItem(
      localDraftKey(props.articleId),
      JSON.stringify({ savedAt: Date.now(), data: buildDraftPayload(), snapshot: snapshot() }),
    )
  }
}

function clearLocalDraft() {
  if (props.articleId && import.meta.client) {
    localStorage.removeItem(localDraftKey(props.articleId))
  }
}

/** 进入编辑器时检查本地草稿是否比服务端新，较新则提示恢复 */
async function promptLocalDraft(id: number, serverUpdatedAt: string) {
  if (!import.meta.client) return
  const raw = localStorage.getItem(localDraftKey(id))
  if (!raw) return
  try {
    const local = JSON.parse(raw) as { savedAt: number; data: ArticleDraftPayload; snapshot: string }
    // 服务端更新时间解析为时间戳（UTC 格式字符串）
    const serverTime = Date.parse(serverUpdatedAt.replace(' ', 'T') + 'Z')
    if (Number.isNaN(serverTime) || local.savedAt <= serverTime) {
      // 本地不较新，直接清掉
      clearLocalDraft()
      return
    }
    try {
      await ElMessageBox.confirm('检测到比服务端更新的本地草稿，是否恢复？', '恢复本地草稿', {
        confirmButtonText: '恢复',
        cancelButtonText: '丢弃',
        type: 'info',
      })
      const d = local.data
      if (d.title !== undefined) form.title = d.title
      if (d.contentMd !== undefined) form.contentMd = d.contentMd
      if (d.summary !== undefined) form.summary = d.summary
      if (d.cover !== undefined) form.cover = d.cover
      if (d.categoryId !== undefined) form.categoryId = d.categoryId
      if (d.tagIds !== undefined) {
        form.tagIds = d.tagIds
        selectedTagValues.value = [...d.tagIds]
      }
      ElMessage.success('已恢复本地草稿，记得保存')
    } catch {
      clearLocalDraft()
    }
  } catch {
    clearLocalDraft()
  }
}

// 监听表单变化：安排自动保存
watch(
  () => [form.title, form.contentMd, form.summary, form.cover, form.categoryId, form.tagIds],
  () => scheduleAutosave(),
  { deep: true },
)

onMounted(async () => {
  await loadMeta()
  if (props.articleId) {
    await loadArticle(props.articleId)
    lastSavedSnapshot = snapshot()
    localDraftTimer = setInterval(writeLocalDraft, LOCAL_DRAFT_INTERVAL)
  }
})

onBeforeUnmount(() => {
  if (autosaveTimer) clearTimeout(autosaveTimer)
  if (localDraftTimer) clearInterval(localDraftTimer)
})

// 离开页面前提醒保存未保存的改动
onBeforeRouteLeave(async () => {
  if (!props.articleId) return true
  if (snapshot() === lastSavedSnapshot) return true
  try {
    await ElMessageBox.confirm('有未保存的修改，确定离开吗？（本地草稿会保留）', '离开确认', {
      type: 'warning',
      confirmButtonText: '离开',
      cancelButtonText: '留下',
    })
    return true
  } catch {
    return false
  }
})
</script>
