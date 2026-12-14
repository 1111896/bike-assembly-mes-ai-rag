<template>
  <div class="change-password-wrapper">
    <div class="change-password-card">
      <h2>修改密码</h2>

      <!-- 密码策略提示 -->
      <el-alert
        title="密码策略"
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 20px"
      >
        <template #default>
          <ul style="margin: 0; padding-left: 20px">
            <li>长度 8-64 位</li>
            <li>必须包含数字、小写字母、大写字母和特殊字符</li>
            <li>不能包含用户名</li>
            <li>不能与近期使用过的密码相同</li>
          </ul>
        </template>
      </el-alert>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="100px"
        size="large"
        @submit.prevent="handleSubmit"
      >
        <!-- 原密码：普通主动修改时必填，首次强制改密时根据后端规则 -->
        <el-form-item v-if="!isForcedChange" label="原密码" prop="oldPassword">
          <el-input
            v-model="form.oldPassword"
            type="password"
            placeholder="请输入原密码"
            show-password
            autocomplete="off"
          />
        </el-form-item>

        <el-form-item label="新密码" prop="newPassword">
          <el-input
            v-model="form.newPassword"
            type="password"
            placeholder="请输入新密码"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>

        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            placeholder="请再次输入新密码"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>

        <el-form-item>
          <el-button
            type="primary"
            native-type="submit"
            :loading="submitting"
            style="width: 100%"
          >
            {{ isForcedChange ? '修改密码并重新登录' : '修改密码' }}
          </el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import request from '@/api/request'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()
const formRef = ref<FormInstance>()
const submitting = ref(false)
const isForcedChange = ref(false)

const form = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: '',
})

const validateConfirmPassword = (_rule: any, value: string, callback: any) => {
  if (value !== form.newPassword) {
    callback(new Error('两次输入的密码不一致'))
  } else {
    callback()
  }
}

const rules = computed<FormRules>(() => {
  const baseRules: FormRules = {
    newPassword: [
      { required: true, message: '请输入新密码', trigger: 'blur' },
      { min: 8, max: 64, message: '密码长度 8-64 位', trigger: 'blur' },
    ],
    confirmPassword: [
      { required: true, message: '请确认新密码', trigger: 'blur' },
      { validator: validateConfirmPassword, trigger: 'blur' },
    ],
  }
  if (!isForcedChange.value) {
    baseRules.oldPassword = [
      { required: true, message: '请输入原密码', trigger: 'blur' },
    ]
  }
  return baseRules
})

import { computed } from 'vue'
import { authStorage } from '@/utils/authStorage'

onMounted(() => {
  // 检查是否为强制改密场景
  const userInfo = authStorage.getItem('userInfo')
  if (userInfo) {
    try {
      const u = JSON.parse(userInfo)
      if (u.mustChangePassword === 1 || u.passwordExpired === true) {
        isForcedChange.value = true
      }
    } catch {
      // ignore
    }
  }
})

// 检查 URL 参数
const query = new URLSearchParams(window.location.search)
if (query.get('forced') === '1') {
  isForcedChange.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const body: Record<string, string> = {
      newPassword: form.newPassword,
    }
    if (!isForcedChange.value) {
      body.oldPassword = form.oldPassword
    }

    await request.put('/admin/sys-user/change-password', body)
    ElMessage.success('密码修改成功，请重新登录')

    // 清除登录状态
    userStore.logout()
    permissionStore.resetPermission()
    authStorage.removeItem('token')
    authStorage.removeItem('refreshToken')
    authStorage.removeItem('userInfo')

    // 跳转登录页
    setTimeout(() => {
      router.replace({ path: '/login', query: { reason: 'password_changed' } })
    }, 800)
  } catch (e: any) {
    // 错误已在拦截器中处理
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.change-password-wrapper {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  background: #f0f2f5;
}

.change-password-card {
  width: 480px;
  padding: 36px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 4px 24px rgba(0, 0, 0, 0.08);
}

.change-password-card h2 {
  text-align: center;
  margin-bottom: 28px;
  color: #303133;
}
</style>
