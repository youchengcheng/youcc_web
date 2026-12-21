<template>
  <div>
    <div class="a-page-head">
      <div>
        <h1 class="a-page-title">分类</h1>
        <p class="a-page-note">共 {{ rows.length }} 个分类</p>
      </div>
      <el-button type="primary" @click="openCreate">新建分类</el-button>
    </div>

    <el-table v-loading="loading" :data="rows">
      <el-table-column prop="id" label="ID" width="64" />
      <el-table-column prop="name" label="名称" min-width="120" />
      <el-table-column prop="slug" label="别名" min-width="120" />
      <el-table-column prop="description" label="描述" min-width="200" show-overflow-tooltip />
      <el-table-column prop="sort" label="排序" width="76" />
      <el-table-column prop="articleCount" label="文章数" width="86" />
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <el-button link type="danger" @click="onDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑分类' : '新建分类'" width="460px" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="70px">
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" maxlength="50" placeholder="如：Java" />
        </el-form-item>
        <el-form-item label="别名" prop="slug">
          <el-input v-model="form.slug" maxlength="100" placeholder="如：java（小写字母、数字和 -）" />
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="255" show-word-limit />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="form.sort" :min="0" />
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
import type { CategoryDto, CategorySavePayload } from '~/types/api'

/** 分类管理：列表与增删改 */
definePageMeta({ layout: 'admin' })

const api = useApi()

const loading = ref(false)
const rows = ref<CategoryDto[]>([])

async function load() {
  loading.value = true
  try {
    rows.value = await api.get<CategoryDto[]>('/admin/categories/list')
  } catch (e: any) {
    ElMessage.error(e?.message || '加载分类失败')
  } finally {
    loading.value = false
  }
}

const dialogVisible = ref(false)
const saving = ref(false)
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const form = reactive<CategorySavePayload>({ name: '', slug: '', description: null, sort: 0 })

const rules: FormRules = {
  name: [{ required: true, message: '请输入分类名称', trigger: 'blur' }],
  slug: [
    { required: true, message: '请输入分类别名', trigger: 'blur' },
    { pattern: /^[a-z0-9-]{1,100}$/, message: '仅支持小写字母、数字和 -，长度 1-100', trigger: 'blur' },
  ],
}

function openCreate() {
  editingId.value = null
  dialogVisible.value = true
}

function openEdit(row: CategoryDto) {
  editingId.value = row.id
  form.name = row.name
  form.slug = row.slug
  form.description = row.description
  form.sort = row.sort
  dialogVisible.value = true
}

function resetForm() {
  editingId.value = null
  form.name = ''
  form.slug = ''
  form.description = null
  form.sort = 0
  formRef.value?.clearValidate()
}

async function onSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    const payload: CategorySavePayload = {
      name: form.name.trim(),
      slug: form.slug.trim(),
      description: form.description?.trim() ? form.description.trim() : null,
      sort: form.sort ?? 0,
    }
    if (editingId.value) {
      await api.put(`/admin/categories/${editingId.value}/update`, payload)
      ElMessage.success('分类已更新')
    } else {
      await api.post('/admin/categories/create', payload)
      ElMessage.success('分类已创建')
    }
    dialogVisible.value = false
    await load()
  } catch (e: any) {
    ElMessage.error(e?.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function onDelete(row: CategoryDto) {
  try {
    await ElMessageBox.confirm(`删除分类「${row.name}」后不可恢复。`, '删除确认', { type: 'warning' })
  } catch {
    return
  }
  try {
    await api.del(`/admin/categories/${row.id}/delete`)
    ElMessage.success('已删除')
    await load()
  } catch (e: any) {
    // 仍被文章引用时后端返回 40901
    ElMessage.error(e?.message || '删除失败')
  }
}

onMounted(load)
</script>
