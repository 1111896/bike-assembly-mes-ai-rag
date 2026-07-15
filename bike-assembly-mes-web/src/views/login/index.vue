<template>
  <div class="login-wrapper">
    <div class="login-card">
      <h2>🚲 自行车装配 MES 系统</h2>
      <el-form ref="formRef" :model="form" :rules="rules" size="large" @submit.prevent="handleLogin">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名" prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="密码" prefix-icon="Lock" show-password />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" native-type="submit" :loading="loading" style="width:100%">
            登 录
          </el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import axios from 'axios'

const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({ username: 'admin', password: '123456' })

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function handleLogin() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    const res = await axios.post('/admin/user/login', form)
    if (res.data?.code === 1) {
      const u = res.data.data
      const { useUserStore } = await import('@/stores/user')
      useUserStore().login({
        id: u.id,
        username: u.username,
        nickname: u.nickname,
        roleId: u.roleId,
        token: u.token,
        permissions: u.permissions || [],
        dataScope: u.dataScope || 'SELF'
      })
      ElMessage.success('登录成功')
      router.replace('/dashboard')
    } else {
      ElMessage.error(res.data?.msg || '登录失败')
    }
  } catch (e: any) {
    ElMessage.error(e.response?.data?.msg || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrapper {
  display: flex; align-items: center; justify-content: center;
  min-height: 100vh; background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}
.login-card {
  width: 400px; padding: 36px; background: #fff; border-radius: 12px; box-shadow: 0 8px 32px rgba(0,0,0,.2);
}
.login-card h2 { text-align: center; margin-bottom: 28px; color: #303133; }
</style>
