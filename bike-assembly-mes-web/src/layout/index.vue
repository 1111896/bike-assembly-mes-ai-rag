<template>
  <div class="layout-container">
    <!-- 顶部栏 -->
    <header class="layout-header">
      <div class="header-left">🚲 自行车装配 MES 系统 <span style="font-size:12px;color:#909399;margin-left:8px">V3.2</span></div>
      <div class="header-right">
        <el-icon><User /></el-icon>
        <span>{{ nickname }}</span>
        <el-button type="danger" link size="small" style="margin-left:12px" @click="handleLogout">退出</el-button>
      </div>
    </header>

    <!-- 主体区 -->
    <div class="layout-body">
      <!-- 左侧菜单：由后端菜单树动态生成 -->
      <aside class="layout-aside">
        <el-menu
          :default-active="activeMenu"
          background-color="#1f2d3d"
          text-color="#bfcbd9"
          active-text-color="#409EFF"
          router
          :collapse="false"
          style="border-right: none"
        >
          <SidebarMenuItem
            v-for="menu in sidebarMenus"
            :key="menu.menuId"
            :menu="menu"
          />
        </el-menu>
      </aside>

      <!-- 主体内容 -->
      <main class="layout-main">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import { ElMessage } from 'element-plus'
import SidebarMenuItem from './SidebarMenuItem.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()

const activeMenu = computed(() => route.path)
const nickname = computed(() => userStore.nickname)
const sidebarMenus = computed(() => permissionStore.sidebarMenus)

/**
 * 用户退出：
 * 1. 调后端登出
 * 2. 清除 Token 和用户信息
 * 3. 清除权限和动态路由
 * 4. 跳转登录页
 */
async function handleLogout() {
  try {
    const axios = (await import('axios')).default
    const token = localStorage.getItem('token')
    await axios.post('/admin/user/logout', null, {
      headers: token ? { token } : {}
    })
  } catch {
    /* ignore */
  }
  userStore.logout()
  permissionStore.resetPermission()
  ElMessage.success('已退出登录')
  router.replace('/login')
}
</script>

<style scoped>
.layout-container {
  display: flex; flex-direction: column; height: 100vh;
}
.layout-header {
  display: flex; align-items: center; justify-content: space-between;
  height: 56px; background: #304156; color: #fff; padding: 0 20px; flex-shrink: 0;
}
.header-left { font-size: 18px; font-weight: 600; }
.header-right { display: flex; align-items: center; gap: 8px; }
.layout-body { display: flex; flex: 1; overflow: hidden; }
.layout-aside {
  width: 220px; background: #1f2d3d; overflow-y: auto; flex-shrink: 0;
}
.layout-main { flex: 1; padding: 20px; overflow-y: auto; background: #f5f7fa; }
</style>
