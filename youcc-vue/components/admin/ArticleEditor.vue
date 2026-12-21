<template>
  <div v-loading="loading">
    <div class="a-editor-bar">
      <div>
        <el-button @click="goBack">返回列表</el-button>
        <span class="a-editor-state">{{ saveStateText }}</span>
      </div>
      <div class="a-editor-actions">
        <el-button :loading="saving" @click="onSave(0)">存为草稿</el-button>
        <el-button v-if="status === 1" type="warning" :loading="saving" @click="onUnpublish">撤回</el-button>
        <el-button type="primary" :loading="saving" @click="onSave(1)">
          {{ status === 1 ? '更新并发布' : '保存并发布' }}
        </el-button>
      </div>
    </div>

    <el-input v-model="form.title" class="a-title-input" placeholder="文章标题" maxlength="200" />

    <div class="a-slug-row">
      <el-input v-model="form.slug" placeholder="文章别名（留空按标题自动生成）" maxlength="200">
        <template #prepend>/articles/</template>
      </el-input>
      <el-button :loading="checkingSlug" @click="checkSlug">检查可用性</el-button>
      <span v-if="slugResult" class="a-slug-result" :class="{ 'is-warn': !slugResult.available }">
        {{ slugResult.available ? '可用' : '已被占用' }}
        <template v-if="slugResult.suggested">
          ，建议
          <el-button link type="primary" @click="applySuggestedSlug">{{ slugResult.suggested }}</el-button>
        </template>
      </span>
    </div>

    <div class="a-editor-body">
      <div class="a-editor-main">
        <ClientOnly>
          <MdEditor v-model="form.contentMd" style="height: 560px" :preview="true" />
          <template #fallback>
            <div class="a-editor-loading">编辑器加载中…</div>
          </template>
        </ClientOnly>
      </div>

      <aside>
        <section class="a-side-card">
          <h2 class="a-side-title">摘要</h2>
          <el-input
            v-model="form.summary"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="留空时后台取正文前 120 字"
          />
        </section>

        <section class="a-side-card">
          <h2 class="a-side-title">发布信息</h2>
          <el-form label-position="top">
            <el-form-item label="封面地址">
              <el-input v-model="form.cover" maxlength="500" placeholder="/media/2026/12/xxx.webp" />
            </el-form-item>
            <el-form-item label="分类">
              <el-select v-model="form.categoryId" clearable placeholder="选择分类（可空）" style="width: 100%">
                <el-option v-for="item in categories" :key="item.id" :label="item.name" :value="item.id" />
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
                style="width: 100%"
                :loading="tagCreating"
                @change="onTagsChange"
              >
                <el-option v-for="item in tags" :key="item.id" :label="item.name" :value="item.id" />
              </el-select>
            </el-form-item>
          </el-form>
          <div class="a-option-row">
            <el-checkbox v-model="form.allowComment">允许评论</el-checkbox>
            <el-checkbox v-model="form.isTop">置顶</el-checkbox>
            <el-checkbox v-model="form.isFeatured">首页推荐</el-checkbox>
          </div>
        </section>
      </aside>
    </div>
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

/** 文章编辑器：Markdown 分屏、slug 校验、发布/草稿、30s 自动保存 + 本地兜底 */
const props = defineProps<{ articleId?: number }>()

const api = useApi()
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

/** 标签选择值：数字=已有标签，字符串=待新建的标签名 */
const selectedTagValues = ref<Array<number | string>>([])
const tagCreating = ref(false)

// ---------- 加载 ----------
async function loadMeta() {
  try {
    const [categoryList, tagList] = await Promise.all([
      api.get<CategoryDto[]>('/admin/categories/list'),
      api.get<TagDto[]>('/admin/tags/list'),
    ])
    categories.value = categoryList
    tags.value = tagList
  } catch (e: any) {
    ElMessage.error(e?.message || '加载分类/标签失败')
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
    await promptLocalDraft(id, detail.updatedAt)
  } catch (e: any) {
    ElMessage.error(e?.message || '加载文章失败')
  } finally {
    loading.value = false
  }
}

// ---------- 标签 ----------
async function onTagsChange(values: Array<number | string>) {
  const pending = values.filter((value): value is string => typeof value === 'string')
  if (pending.length === 0) {
    form.tagIds = values.filter((value): value is number => typeof value === 'number')
    return
  }
  tagCreating.value = true
  try {
    const created: number[] = []
    for (const raw of pending) {
      const name = raw.trim()
      if (!name) continue
      try {
        const tag = await api.post<TagDto>('/admin/tags/create', { name, slug: suggestTagSlug(name) })
        tags.value.push(tag)
        created.push(tag.id)
      } catch (e: any) {
        ElMessage.warning(`标签「${name}」创建失败：${e?.message || ''}`)
      }
    }
    form.tagIds = [...values.filter((value): value is number => typeof value === 'number'), ...created]
    selectedTagValues.value = [...form.tagIds]
  } finally {
    tagCreating.value = false
  }
}

/** 名称转 slug：非字母数字压成 -；为空时给随机后缀 */
function suggestTagSlug(name: string): string {
  const slug = name
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 100)
  return slug || `tag-${Date.now().toString(36)}`
}

// ---------- slug 检查 ----------
const checkingSlug = ref(false)
const slugResult = ref<SlugAvailable | null>(null)

async function checkSlug() {
  if (!form.slug.trim()) {
    ElMessage.info('请先输入别名，留空保存时会自动生成')
    return
  }
  checkingSlug.value = true
  try {
    slugResult.value = await api.get<SlugAvailable>('/admin/articles/slug-available', {
      slug: form.slug.trim(),
      suggest: 1,
    })
  } catch (e: any) {
    ElMessage.error(e?.message || '检查失败')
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
      lastSavedSnapshot = snapshot()
      clearLocalDraft()
      ElMessage.success(targetStatus === 1 ? '已更新并发布' : '已保存')
    } else {
      const created = await api.post<ArticleAdminDetail>('/admin/articles', payload)
      ElMessage.success(targetStatus === 1 ? '已创建并发布' : '已创建草稿')
      await router.replace(`/admin/articles/${created.id}`)
    }
  } catch (e: any) {
    ElMessage.error(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function onUnpublish() {
  if (!props.articleId) return
  try {
    await ElMessageBox.confirm('撤回后文章变为草稿，前台不可见。', '撤回确认', { type: 'warning' })
  } catch {
    return
  }
  saving.value = true
  try {
    await api.put(`/admin/articles/${props.articleId}/unpublish`)
    status.value = 0
    ElMessage.success('已撤回为草稿')
  } catch (e: any) {
    ElMessage.error(e?.message || '撤回失败')
  } finally {
    saving.value = false
  }
}

function goBack() {
  router.push('/admin/articles')
}

// ---------- 自动保存 ----------
const AUTOSAVE_DELAY = 30_000
const LOCAL_DRAFT_INTERVAL = 10_000
const saveStateText = ref('')
let autosaveTimer: ReturnType<typeof setTimeout> | null = null
let localDraftTimer: ReturnType<typeof setInterval> | null = null
let lastSavedSnapshot = ''

function localDraftKey(id: number) {
  return `youcc:draft:${id}`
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

function scheduleAutosave() {
  if (!props.articleId) return
  if (autosaveTimer) clearTimeout(autosaveTimer)
  autosaveTimer = setTimeout(autoSaveDraft, AUTOSAVE_DELAY)
}

async function autoSaveDraft() {
  if (!props.articleId) return
  const current = snapshot()
  if (current === lastSavedSnapshot) return
  try {
    const res = await api.put<DraftSaved>(`/admin/articles/${props.articleId}/draft`, buildDraftPayload())
    lastSavedSnapshot = current
    saveStateText.value = `草稿已自动保存 ${res.savedAt}`
  } catch {
    saveStateText.value = '自动保存失败，已写入本地草稿'
  }
}

function writeLocalDraft() {
  if (!props.articleId || !import.meta.client) return
  localStorage.setItem(
    localDraftKey(props.articleId),
    JSON.stringify({ savedAt: Date.now(), data: buildDraftPayload(), snapshot: snapshot() }),
  )
}

function clearLocalDraft() {
  if (props.articleId && import.meta.client) {
    localStorage.removeItem(localDraftKey(props.articleId))
  }
}

/** 本地草稿比服务端新时提示恢复 */
async function promptLocalDraft(id: number, serverUpdatedAt: string) {
  if (!import.meta.client) return
  const raw = localStorage.getItem(localDraftKey(id))
  if (!raw) return
  try {
    const local = JSON.parse(raw) as { savedAt: number; data: ArticleDraftPayload; snapshot: string }
    const serverTime = Date.parse(`${serverUpdatedAt.replace(' ', 'T')}Z`)
    if (Number.isNaN(serverTime) || local.savedAt <= serverTime) {
      clearLocalDraft()
      return
    }
    try {
      await ElMessageBox.confirm('检测到比服务端更新的本地草稿，是否恢复？', '恢复本地草稿', {
        confirmButtonText: '恢复',
        cancelButtonText: '丢弃',
        type: 'info',
      })
      const draft = local.data
      if (draft.title !== undefined) form.title = draft.title
      if (draft.contentMd !== undefined) form.contentMd = draft.contentMd
      if (draft.summary !== undefined) form.summary = draft.summary
      if (draft.cover !== undefined) form.cover = draft.cover
      if (draft.categoryId !== undefined) form.categoryId = draft.categoryId
      if (draft.tagIds !== undefined) {
        form.tagIds = draft.tagIds
        selectedTagValues.value = [...draft.tagIds]
      }
      ElMessage.success('已恢复本地草稿，记得保存')
    } catch {
      clearLocalDraft()
    }
  } catch {
    clearLocalDraft()
  }
}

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
