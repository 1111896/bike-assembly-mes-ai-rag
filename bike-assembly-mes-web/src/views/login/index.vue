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
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import axios from 'axios'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'

const route = useRoute()
const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)

// [前端调用] 表单数据绑定到 form 响应式对象，username 和 password 由 v-model 双向绑定
// 注意：演示环境默认填入 admin/123456
const form = reactive({ username: 'admin', password: '123456' })

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

/**
 * [前端调用] 登录按钮点击后执行的方法。
 * 完整调用链：handleLogin → axios.post('/admin/user/login', form) → 后端 UserController.login
 * @description
 * 1. Element Plus 表单校验 → 2. axios POST 请求 → 3. 保存双 Token 到 localStorage
 * → 4. 保存用户信息到 Pinia store → 5. 清除旧权限 → 6. 密码安全判断 → 7. 路由跳转
 */
async function handleLogin() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    // [前端调用] 直接调用 axios.post 发送登录请求（未经过统一 API 封装）
    const res = await axios.post('/admin/user/login', form)
    // code === 1 表示后端返回成功（Result.success）
    if (res.data?.code === 1) {
      const u = res.data.data
      const userStore = useUserStore()
      const permissionStore = usePermissionStore()

      // [Token] 保存双 Token 到 localStorage
      // token（Access Token）：后续请求通过拦截器自动携带在请求头中
      // refreshToken：401 时由拦截器自动调用刷新接口
      if (u.accessToken) localStorage.setItem('token', u.accessToken)
      if (u.refreshToken) localStorage.setItem('refreshToken', u.refreshToken)

      // [数据转换] 将后端返回的 UserLoginVO 保存到 Pinia userStore
      // permissions 数组用于前端按钮权限判断（v-permission 指令）
      // dataScope 用于数据范围控制（ALL / DEPT / SELF）
      userStore.login({
        id: u.id,
        username: u.username,
        nickname: u.nickname,
        roleId: u.roleId,
        token: u.accessToken || u.token,
        permissions: u.permissions || [],
        dataScope: u.dataScope || 'SELF',
        mustChangePassword: u.mustChangePassword,
        passwordExpired: u.passwordExpired,
      })

      // 清除旧的权限状态（确保切换账号时残留的菜单和路由被清理）
      permissionStore.resetPermission()

      ElMessage.success('登录成功')

      // [业务规则] 强制改密判断：mustChangePassword=1（首次登录/管理员重置）或 passwordExpired=true（密码过期）
      if (u.mustChangePassword === 1 || u.passwordExpired === true) {
        router.replace({ path: '/change-password', query: { forced: '1' } })
        return
      }

      // [前端调用] 路由跳转到目标页（URL 中的 redirect 参数）或首页
      // 路由守卫 beforeEnter 会检测 permissionStore.routesLoaded=false，自动调用 /admin/user/menus 加载动态路由
      const redirect = (route.query.redirect as string) || '/'
      router.replace(redirect)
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
