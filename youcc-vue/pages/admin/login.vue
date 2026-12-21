<template>
  <div class="a-login">
    <div class="a-login-inner">
      <h1 class="a-login-brand">YouCC<span>Blog</span></h1>
      <p class="a-login-note">后台管理登录</p>

      <el-form
        ref="formRef"
        class="a-login-form"
        :model="form"
        :rules="rules"
        label-position="top"
        @submit.prevent="onSubmit"
      >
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
        <el-button class="a-login-submit" type="primary" size="large" :loading="loading" @click="onSubmit">
          登录
        </el-button>
      </el-form>

      <p class="a-login-foot">
        <NuxtLink to="/">返回首页</NuxtLink>
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

/** 后台登录：令牌存 localStorage，登录后进入文章列表 */
definePageMeta({ layout: false })

const auth = useAuth()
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
    ElMessage.error(e?.message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>
