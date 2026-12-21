<template>
  <div class="flex min-h-screen bg-[var(--color-bg)] text-[var(--color-text)]">
    <!-- 侧边栏 -->
    <aside class="flex w-56 shrink-0 flex-col border-r border-[var(--color-border)]">
      <div class="flex h-14 items-center border-b border-[var(--color-border)] px-3 text-base font-bold text-[var(--color-primary)]">
        <NuxtLink to="/admin/articles">YouCC 后台</NuxtLink>
      </div>
      <el-menu
        :default-active="activePath"
        router
        class="flex-1 border-r-0"
      >
        <el-menu-item index="/admin/articles">
          <span>文章管理</span>
        </el-menu-item>
        <el-menu-item index="/admin/categories">
          <span>分类管理</span>
        </el-menu-item>
        <el-menu-item index="/admin/tags">
          <span>标签管理</span>
        </el-menu-item>
      </el-menu>
    </aside>

    <!-- 主区域 -->
    <div class="flex min-w-0 flex-1 flex-col">
      <header class="flex h-14 items-center justify-between border-b border-[var(--color-border)] px-5">
        <span class="text-sm text-[var(--color-muted)]">
          {{ auth.user ? `你好，${auth.user.nickname || auth.user.username}` : '' }}
        </span>
        <div class="flex items-center gap-3">
          <NuxtLink to="/" target="_blank" class="text-sm text-[var(--color-muted)] hover:underline">
            查看前台
          </NuxtLink>
          <el-button size="small" @click="passwordVisible = true">修改密码</el-button>
          <el-button size="small" type="danger" plain :loading="loggingOut" @click="onLogout">登出</el-button>
        </div>
      </header>

      <main class="flex-1 overflow-auto p-5">
        <slot />
      </main>
    </div>

    <!-- 修改密码 -->
    <el-dialog v-model="passwordVisible" title="修改密码" width="400px" @closed="resetPasswordForm">
      <el-form ref="passwordFormRef" :model="passwordForm" :rules="passwordRules" label-width="80px">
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
        <el-button type="primary" :loading="passwordSaving" @click="onChangePassword">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useAuthStore } from '~/stores/auth'
import { ApiError } from '~/utils/api-error'

const auth = useAuthStore()
const api = useApiFetch()
const route = useRoute()
const router = useRouter()

/** 高亮菜单：文章编辑页也归属「文章管理」 */
const activePath = computed(() => {
  if (route.path.startsWith('/admin/articles')) return '/admin/articles'
  if (route.path.startsWith('/admin/categories')) return '/admin/categories'
  if (route.path.startsWith('/admin/tags')) return '/admin/tags'
  return route.path
})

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

function resetPasswordForm() {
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
    // 修改密码会吊销全部令牌，回登录页重新登录
    auth.clear()
    await router.push('/admin/login')
  } catch (e: any) {
    ElMessage.error(e instanceof ApiError ? e.message : '修改失败')
  } finally {
    passwordSaving.value = false
  }
}
</script>
