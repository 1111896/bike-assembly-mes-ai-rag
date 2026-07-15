<template>
  <div class="error-page">
    <div class="error-card">
      <h1>403</h1>
      <p>抱歉，您没有权限访问此页面</p>
      <p class="sub">当前账号未分配系统权限，请联系管理员或切换账号</p>
      <div class="actions">
        <el-button @click="goHome">返回首页</el-button>
        <el-button type="primary" @click="handleLogout">退出登录</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import { ElMessage } from 'element-plus'

const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()

function goHome() {
  const firstRoute = permissionStore.getFirstAccessibleRoute()
  router.replace(firstRoute || '/')
}

function handleLogout() {
  userStore.logout()
  permissionStore.resetPermission()
  ElMessage.success('已退出登录')
  router.replace('/login')
}
</script>

<style scoped>
.error-page {
  display: flex; align-items: center; justify-content: center;
  min-height: 100vh; background: #f5f7fa;
}
.error-card {
  text-align: center; padding: 60px;
}
.error-card h1 { font-size: 72px; color: #e6a23c; margin-bottom: 16px; }
.error-card p { font-size: 16px; color: #606266; }
.error-card .sub { font-size: 13px; color: #909399; margin-bottom: 24px; }
.actions { margin-top: 16px; }
</style>
