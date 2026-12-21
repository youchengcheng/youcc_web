<template>
  <div class="a-shell">
    <aside class="a-rail">
      <NuxtLink to="/admin/articles" class="a-rail-brand">
        <b>YouCC</b><span>Blog 后台</span>
      </NuxtLink>

      <nav class="a-rail-nav" aria-label="后台导航">
        <NuxtLink to="/admin/articles">文章</NuxtLink>
        <NuxtLink to="/admin/categories">分类</NuxtLink>
        <NuxtLink to="/admin/tags">标签</NuxtLink>
      </nav>

      <div class="a-rail-foot">
        <NuxtLink to="/" target="_blank">查看前台</NuxtLink>
        <button type="button" :disabled="loggingOut" @click="onLogout">
          {{ loggingOut ? '正在退出…' : '退出登录' }}
        </button>
      </div>
    </aside>

    <div class="a-main">
      <header class="a-top">
        <span class="a-user">{{ user ? `你好，${user.nickname || user.username}` : '' }}</span>
        <el-button size="small" @click="passwordVisible = true">修改密码</el-button>
      </header>

      <main class="a-content">
        <slot />
      </main>
    </div>

    <el-dialog v-model="passwordVisible" title="修改密码" width="400px" @closed="resetPassword">
      <el-form ref="passwordFormRef" :model="passwordForm" :rules="passwordRules" label-width="84px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="passwordForm.oldPassword" type="password" show-password autocomplete="current-password" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="passwordForm.newPassword" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirm">
          <el-input v-model="passwordForm.confirm" type="password" show-password autocomplete="new-password" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="passwordVisible = false">取消</el-button>
        <el-button type="primary" :loading="passwordSaving" @click="onChangePassword">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'

/** 后台工作台布局：左侧深色导航 + 右侧内容区 */
const auth = useAuth()
const { user } = auth
const api = useApi()
const router = useRouter()

const loggingOut = ref(false)

async function onLogout() {
  loggingOut.value = true
  try {
    await auth.logout()
    await router.push('/admin/login')
  } finally {
    loggingOut.value = false
  }
}

// ---------- 修改密码 ----------
const passwordVisible = ref(false)
const passwordSaving = ref(false)
const passwordFormRef = ref<FormInstance>()
const passwordForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const passwordRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 8, max: 64, message: '新密码长度需在 8-64 之间', trigger: 'blur' },
  ],
  confirm: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== passwordForm.newPassword) callback(new Error('两次输入的密码不一致'))
        else callback()
      },
      trigger: 'blur',
    },
  ],
}

function resetPassword() {
  passwordForm.oldPassword = ''
  passwordForm.newPassword = ''
  passwordForm.confirm = ''
}

async function onChangePassword() {
  const valid = await passwordFormRef.value?.validate().catch(() => false)
  if (!valid) return
  passwordSaving.value = true
  try {
    await api.put('/admin/auth/password', {
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword,
    })
    ElMessage.success('密码已修改，请重新登录')
    passwordVisible.value = false
    auth.clear()
    await router.push('/admin/login')
  } catch (e: any) {
    ElMessage.error(e?.message || '修改失败')
  } finally {
    passwordSaving.value = false
  }
}
</script>
