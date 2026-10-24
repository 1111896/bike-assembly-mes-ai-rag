<template>
  <div class="error-page">
    <div class="error-card">
      <h1>404</h1>
      <p>抱歉，您访问的页面不存在</p>
      <el-button type="primary" @click="goHome">返回首页</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
const router = useRouter()
function goHome() {
  router.replace('/')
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
.error-card h1 { font-size: 72px; color: #409eff; margin-bottom: 16px; }
.error-card p { font-size: 16px; color: #606266; margin-bottom: 24px; }
</style>
