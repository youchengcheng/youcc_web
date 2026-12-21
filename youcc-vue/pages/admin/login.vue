<template>
  <div class="flex min-h-screen items-center justify-center bg-[var(--color-bg)] px-4 text-[var(--color-text)]">
    <div class="w-full max-w-sm">
      <div class="mb-8 text-center">
        <h1 class="text-2xl font-bold text-[var(--color-primary)]">YouCC Blog</h1>
        <p class="mt-2 text-sm text-[var(--color-muted)]">后台管理登录</p>
      </div>

      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="onSubmit">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="请输入用户名" autocomplete="username" size="large" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            autocomplete="current-password"
            show-password
            size="large"
            @keyup.enter="onSubmit"
          />
        </el-form-item>
        <el-button type="primary" size="large" class="w-full" :loading="loading" @click="onSubmit">
          登录
        </el-button>
      </el-form>

      <p class="mt-6 text-center text-xs text-[var(--color-muted)]">
        <NuxtLink to="/" class="hover:underline">返回首页</NuxtLink>
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useAuthStore } from '~/stores/auth'
import { ApiError } from '~/utils/api-error'

definePageMeta({ layout: false })

const auth = useAuthStore()
const router = useRouter()

const formRef = ref<FormInstance>()
const form = reactive({ username: '', password: '' })
const loading = ref(false)

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function onSubmit() {
  if (loading.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await auth.login(form.username, form.password)
    ElMessage.success('登录成功')
    await router.push('/admin/articles')
  } catch (e: any) {
    if (e instanceof ApiError) {
      // 42901：登录限流或连续失败锁定
      ElMessage.error(e.message || '登录失败')
    } else {
      ElMessage.error('网络异常，请稍后重试')
    }
  } finally {
    loading.value = false
  }
}
</script>
