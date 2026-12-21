<template>
  <div>
    <div class="mb-4 flex items-center justify-between">
      <h2 class="text-lg font-semibold">标签管理</h2>
      <el-button type="primary" @click="openCreate">新建标签</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" border stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="名称" min-width="140" />
      <el-table-column prop="slug" label="别名" min-width="140" />
      <el-table-column prop="articleCount" label="文章数" width="90" />
      <el-table-column prop="createdAt" label="创建时间" width="170" />
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑标签' : '新建标签'" width="420px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="60px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" maxlength="50" placeholder="如：Redis" />
        </el-form-item>
        <el-form-item label="别名" prop="slug">
          <el-input v-model="form.slug" maxlength="100" placeholder="如：redis（小写字母、数字和 -）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="onSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import type { TagDto, TagSavePayload } from '~/types/api'
import { ApiError } from '~/utils/api-error'

definePageMeta({ layout: 'admin' })

const api = useApiFetch()

const loading = ref(false)
const rows = ref<TagDto[]>([])

async function load() {
  loading.value = true
  try {
    rows.value = await api.get<TagDto[]>('/admin/tags/list')
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '加载标签失败')
  } finally {
    loading.value = false
  }
}

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<TagSavePayload>({ name: '', slug: '' })

const rules: FormRules = {
  name: [{ required: true, message: '请输入标签名称', trigger: 'blur' }],
  slug: [
    { required: true, message: '请输入标签别名', trigger: 'blur' },
    {
      pattern: /^[a-z0-9-]{1,100}$/,
      message: '仅支持小写字母、数字和 -，长度 1-100',
      trigger: 'blur',
    },
  ],
}

function openCreate() {
  editingId.value = null
  dialogVisible.value = true
}

function openEdit(row: TagDto) {
  editingId.value = row.id
  form.name = row.name
  form.slug = row.slug
  dialogVisible.value = true
}

function resetForm() {
  editingId.value = null
  form.name = ''
  form.slug = ''
  formRef.value?.clearValidate()
}

async function onSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload: TagSavePayload = { name: form.name, slug: form.slug }
    if (editingId.value) {
      await api.put(`/admin/tags/${editingId.value}/update`, payload)
      ElMessage.success('标签已更新')
    } else {
      await api.post('/admin/tags/create', payload)
      ElMessage.success('标签已创建')
    }
    dialogVisible.value = false
    await load()
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '保存失败')
  } finally {
    saving.value = false
  }
}

async function onDelete(row: TagDto) {
  try {
    await ElMessageBox.confirm(
      `确定删除标签「${row.name}」吗？该标签与文章的关联会一并清理。`,
      '删除确认',
      { type: 'warning' },
    )
  } catch {
    return
  }
  try {
    await api.del(`/admin/tags/${row.id}/delete`)
    ElMessage.success('已删除')
    await load()
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '删除失败')
  }
}

onMounted(load)
</script>
