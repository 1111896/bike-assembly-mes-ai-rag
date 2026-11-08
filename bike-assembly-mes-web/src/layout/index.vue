<template>
  <div class="layout-container" :class="{ 'is-sidebar-collapsed': collapsed, 'is-production-screen': route.path === '/dashboard' }">
    <aside class="layout-aside">
      <button class="brand" type="button" aria-label="返回系统首页" @click="goHome">
        <span class="brand-mark">🚲</span>
        <span class="brand-copy">
          <strong>自行车装配 MES</strong>
          <small>Manufacturing System · V3.2</small>
        </span>
      </button>

      <div class="sidebar-section-label">业务导航</div>

      <div class="sidebar-menu-scroll">
        <el-menu
          :default-active="activeMenu"
          :collapse="collapsed"
          :collapse-transition="false"
          :unique-opened="true"
          router
        >
          <SidebarMenuItem
            v-for="menu in sidebarMenus"
            :key="menu.menuId"
            :menu="menu"
          />
        </el-menu>
      </div>

      <div class="sidebar-footer">
        <span class="status-dot" />
        <span class="sidebar-footer-copy">
          <strong>系统运行正常</strong>
          <small>服务状态在线</small>
        </span>
      </div>
    </aside>

    <section class="layout-shell">
      <header class="layout-header">
        <div class="header-left">
          <el-button class="collapse-button" text circle @click="toggleSidebar">
            <el-icon :size="19">
              <Expand v-if="collapsed" />
              <Fold v-else />
            </el-icon>
          </el-button>

          <div class="header-title-group">
            <div class="breadcrumb-line">
              <span>MES 工作台</span>
              <el-icon><ArrowRight /></el-icon>
              <strong>{{ currentTitle }}</strong>
            </div>
            <span class="header-subtitle">生产制造全流程数字化管理</span>
          </div>
        </div>

        <div class="header-right">
          <div class="header-status">
            <span class="status-dot" />
            <span>运行中</span>
          </div>

          <el-dropdown trigger="click" @command="handleUserCommand">
            <button class="user-menu-trigger" type="button">
              <span class="user-avatar">{{ avatarText }}</span>
              <span class="user-copy">
                <strong>{{ nickname }}</strong>
                <small>{{ username || '系统用户' }}</small>
              </span>
              <el-icon class="user-arrow"><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="changePassword">
                  <el-icon><Lock /></el-icon>
                  修改密码
                </el-dropdown-item>
                <el-dropdown-item command="faceSecurity">
                  <el-icon><Lock /></el-icon>
                  人脸登录设置
                </el-dropdown-item>
                <el-dropdown-item divided command="logout">
                  <el-icon><SwitchButton /></el-icon>
                  退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="layout-main">
        <router-view v-slot="{ Component, route: currentRoute }">
          <transition name="page-fade" mode="out-in">
            <component :is="Component" :key="currentRoute.fullPath" />
          </transition>
        </router-view>
      </main>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import SidebarMenuItem from './SidebarMenuItem.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()

const collapsed = ref(false)
let hasInitializedResponsive = false

const activeMenu = computed(() => route.path)
const currentTitle = computed(() => String(route.meta.title || '工作台'))
const nickname = computed(() => userStore.nickname)
const username = computed(() => userStore.username)
const sidebarMenus = computed(() => permissionStore.sidebarMenus)
const avatarText = computed(() => (nickname.value || username.value || '用').trim().slice(0, 1).toUpperCase())

function syncResponsiveState() {
  if (!hasInitializedResponsive) {
    collapsed.value = window.innerWidth < 1180
    hasInitializedResponsive = true
    return
  }

  if (window.innerWidth < 768) {
    collapsed.value = true
  }
}

onMounted(() => {
  syncResponsiveState()
  window.addEventListener('resize', syncResponsiveState)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', syncResponsiveState)
})

function toggleSidebar() {
  collapsed.value = !collapsed.value
}

function goHome() {
  const firstRoute = permissionStore.getFirstAccessibleRoute()
  router.push(firstRoute || '/')
}

function handleUserCommand(command: string) {
  if (command === 'faceSecurity') {
    router.push('/account/security')
    return
  }
  if (command === 'changePassword') {
    router.push('/change-password')
    return
  }

  if (command === 'logout') {
    handleLogout()
  }
}

/**
 * 本地退出立即生效；远端使用捕获的凭据尽力撤销会话。
 */
async function handleLogout() {
  const token = localStorage.getItem('token')
  userStore.logout()
  permissionStore.resetPermission()
  ElMessage.success('已退出登录')
  router.replace('/login')

  try {
    const axios = (await import('axios')).default
    const url = new URL(import.meta.env.VITE_API_BASE_URL || '/', window.location.origin + '/')
    url.pathname = url.pathname.replace(/\/+$/, '') + '/admin/user/logout'
    url.search = ''
    url.hash = ''
    await axios.post(url.toString(), null, {
      headers: token ? { token } : {},
      timeout: 10000
    })
  } catch {
    /* 后端登出失败或超时不影响已经完成的本地退出 */
  }
}
</script>

<style scoped lang="scss">
.layout-container {
  display: flex;
  width: 100%;
  height: 100vh;
  min-width: 0;
  overflow: hidden;
  background: var(--mes-bg-page);
}

.layout-aside {
  position: relative;
  z-index: 20;
  display: flex;
  flex: 0 0 var(--mes-sidebar-width);
  flex-direction: column;
  width: var(--mes-sidebar-width);
  min-width: 0;
  overflow: hidden;
  color: #d7e0ec;
  background:
    radial-gradient(circle at 12% 8%, rgb(59 130 246 / 16%), transparent 30%),
    linear-gradient(180deg, #17263a 0%, #132033 100%);
  box-shadow: 10px 0 34px rgb(15 23 42 / 9%);
  transition: width var(--mes-transition), flex-basis var(--mes-transition);
}

.brand {
  display: flex;
  align-items: center;
  width: 100%;
  height: 76px;
  padding: 0 20px;
  color: inherit;
  text-align: left;
  background: transparent;
  border: 0;
  border-bottom: 1px solid rgb(255 255 255 / 7%);
  cursor: pointer;
}

.brand-mark {
  display: inline-flex;
  flex: 0 0 40px;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  font-size: 21px;
  background: linear-gradient(145deg, #3b82f6, #2563eb);
  border: 1px solid rgb(255 255 255 / 18%);
  border-radius: 12px;
  box-shadow: 0 8px 24px rgb(37 99 235 / 28%);
}

.brand-copy {
  display: flex;
  min-width: 0;
  margin-left: 12px;
  overflow: hidden;
  flex-direction: column;
  white-space: nowrap;
  transition: opacity var(--mes-transition), width var(--mes-transition), margin var(--mes-transition);

  strong {
    overflow: hidden;
    color: #f8fbff;
    font-size: 16px;
    font-weight: 700;
    letter-spacing: 0.2px;
    text-overflow: ellipsis;
  }

  small {
    margin-top: 4px;
    color: #8293aa;
    font-size: 10px;
    letter-spacing: 0.35px;
  }
}

.sidebar-section-label {
  padding: 20px 22px 8px;
  color: #6f8199;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 1.6px;
  white-space: nowrap;
  transition: opacity var(--mes-transition);
}

.sidebar-menu-scroll {
  flex: 1;
  min-height: 0;
  padding: 2px 10px 16px;
  overflow-x: hidden;
  overflow-y: auto;
}

:deep(.el-menu) {
  width: 100%;
  background: transparent;
  border-right: 0;
}

:deep(.el-menu--collapse) {
  width: 52px;
}

:deep(.el-menu-item),
:deep(.el-sub-menu__title) {
  height: 48px;
  margin: 3px 0;
  padding-right: 13px;
  color: #aebdce;
  font-size: 14px;
  border-radius: 9px;
  transition: color var(--mes-transition-fast), background-color var(--mes-transition-fast), transform var(--mes-transition-fast);
}

:deep(.el-menu-item .el-icon),
:deep(.el-sub-menu__title .el-icon) {
  width: 20px;
  margin-right: 12px;
  color: #8da1b9;
  font-size: 18px;
  transition: color var(--mes-transition-fast);
}

:deep(.el-menu-item:hover),
:deep(.el-sub-menu__title:hover) {
  color: #f3f8ff;
  background: rgb(255 255 255 / 7%);
}

:deep(.el-menu-item:hover .el-icon),
:deep(.el-sub-menu__title:hover .el-icon) {
  color: #bfdbfe;
}

:deep(.el-menu-item.is-active) {
  color: #fff;
  font-weight: 600;
  background: linear-gradient(90deg, rgb(37 99 235 / 90%), rgb(59 130 246 / 72%));
  box-shadow: 0 8px 20px rgb(37 99 235 / 20%);
}

:deep(.el-menu-item.is-active::before) {
  position: absolute;
  top: 12px;
  left: 0;
  width: 3px;
  height: 24px;
  background: #bfdbfe;
  border-radius: 0 4px 4px 0;
  content: '';
}

:deep(.el-menu-item.is-active .el-icon) {
  color: #fff;
}

:deep(.el-sub-menu .el-menu-item) {
  min-width: 0;
  padding-left: 49px !important;
  color: #92a4ba;
  background: transparent;
}

:deep(.el-sub-menu.is-opened > .el-sub-menu__title) {
  color: #e5edf8;
}

.sidebar-footer {
  display: flex;
  align-items: center;
  min-height: 68px;
  margin: 0 12px 14px;
  padding: 13px 14px;
  background: rgb(255 255 255 / 4%);
  border: 1px solid rgb(255 255 255 / 7%);
  border-radius: 11px;
  white-space: nowrap;
  transition: padding var(--mes-transition), margin var(--mes-transition);
}

.status-dot {
  display: inline-block;
  flex: 0 0 8px;
  width: 8px;
  height: 8px;
  background: #22c55e;
  border-radius: 50%;
  box-shadow: 0 0 0 4px rgb(34 197 94 / 13%);
}

.sidebar-footer-copy {
  display: flex;
  min-width: 0;
  margin-left: 12px;
  overflow: hidden;
  flex-direction: column;
  transition: opacity var(--mes-transition), width var(--mes-transition), margin var(--mes-transition);

  strong {
    color: #dce7f4;
    font-size: 12px;
    font-weight: 600;
  }

  small {
    margin-top: 3px;
    color: #71839a;
    font-size: 10px;
  }
}

.layout-shell {
  display: flex;
  flex: 1;
  min-width: 0;
  flex-direction: column;
}

.layout-header {
  position: relative;
  z-index: 10;
  display: flex;
  flex: 0 0 var(--mes-header-height);
  align-items: center;
  justify-content: space-between;
  height: var(--mes-header-height);
  padding: 0 24px;
  background: rgb(255 255 255 / 94%);
  border-bottom: 1px solid var(--mes-border-light);
  backdrop-filter: blur(12px);
}

.header-left,
.header-right {
  display: flex;
  align-items: center;
  min-width: 0;
}

.collapse-button {
  flex: 0 0 auto;
  margin-right: 14px;
  color: var(--mes-text-secondary);
  background: var(--mes-bg-soft);
  border: 1px solid var(--mes-border);
}

.collapse-button:hover {
  color: var(--mes-primary);
  background: var(--mes-primary-soft);
  border-color: #c8dcff;
}

.header-title-group {
  min-width: 0;
}

.breadcrumb-line {
  display: flex;
  align-items: center;
  min-width: 0;
  color: var(--mes-text-muted);
  font-size: 13px;
  white-space: nowrap;

  .el-icon {
    margin: 0 8px;
    font-size: 11px;
  }

  strong {
    overflow: hidden;
    color: var(--mes-text-primary);
    font-weight: 600;
    text-overflow: ellipsis;
  }
}

.header-subtitle {
  display: block;
  margin-top: 5px;
  color: var(--mes-text-placeholder);
  font-size: 11px;
}

.header-right {
  gap: 16px;
  margin-left: 18px;
}

.header-status {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 11px;
  color: #15803d;
  font-size: 12px;
  font-weight: 600;
  background: #f0fdf4;
  border: 1px solid #dcfce7;
  border-radius: 999px;
}

.user-menu-trigger {
  display: flex;
  align-items: center;
  min-width: 0;
  padding: 5px 7px 5px 5px;
  color: inherit;
  background: transparent;
  border: 0;
  border-radius: 10px;
  cursor: pointer;
  transition: background-color var(--mes-transition-fast);
}

.user-menu-trigger:hover {
  background: var(--mes-bg-soft);
}

.user-avatar {
  display: inline-flex;
  flex: 0 0 36px;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  color: #fff;
  font-size: 14px;
  font-weight: 700;
  background: linear-gradient(145deg, #2563eb, #0ea5e9);
  border-radius: 10px;
  box-shadow: 0 5px 14px rgb(37 99 235 / 22%);
}

.user-copy {
  display: flex;
  min-width: 0;
  margin: 0 10px;
  flex-direction: column;
  text-align: left;

  strong {
    max-width: 120px;
    overflow: hidden;
    color: var(--mes-text-primary);
    font-size: 13px;
    font-weight: 600;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  small {
    max-width: 120px;
    margin-top: 2px;
    overflow: hidden;
    color: var(--mes-text-muted);
    font-size: 10px;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.user-arrow {
  color: var(--mes-text-placeholder);
  font-size: 12px;
}

.layout-main {
  flex: 1;
  min-width: 0;
  padding: 22px;
  overflow-x: hidden;
  overflow-y: auto;
  background:
    linear-gradient(180deg, rgb(240 245 252 / 72%) 0, transparent 180px),
    var(--mes-bg-page);
}

/* Keep the original blue-white shell; only the dashboard owns its inner spacing. */
.is-production-screen {
  .layout-main { padding: 0; background: var(--mes-bg-page); }
}

.is-sidebar-collapsed {
  .layout-aside {
    flex-basis: var(--mes-sidebar-collapsed-width);
    width: var(--mes-sidebar-collapsed-width);
  }

  .brand {
    justify-content: center;
    padding: 0;
  }

  .brand-copy,
  .sidebar-section-label,
  .sidebar-footer-copy {
    width: 0;
    margin: 0;
    opacity: 0;
  }

  .sidebar-menu-scroll {
    padding-right: 10px;
    padding-left: 10px;
  }

  .sidebar-footer {
    justify-content: center;
    min-height: 48px;
    margin-right: 10px;
    margin-left: 10px;
    padding: 10px;
  }

  :deep(.el-menu-item),
  :deep(.el-sub-menu__title) {
    justify-content: center;
    padding: 0 !important;
  }

  :deep(.el-menu-item .el-icon),
  :deep(.el-sub-menu__title .el-icon) {
    margin: 0;
  }
}

.page-fade-enter-active,
.page-fade-leave-active {
  transition: opacity 0.18s ease, transform 0.18s ease;
}

.page-fade-enter-from {
  opacity: 0;
  transform: translateY(4px);
}

.page-fade-leave-to {
  opacity: 0;
  transform: translateY(-2px);
}

@media (max-width: 900px) {
  .layout-header {
    padding: 0 16px;
  }

  .layout-main {
    padding: 16px;
  }

  .header-status,
  .header-subtitle {
    display: none;
  }
}

@media (max-width: 640px) {
  .layout-main {
    padding: 12px;
  }

  .header-title-group {
    display: none;
  }

  .header-right {
    margin-left: auto;
  }

  .user-copy {
    display: none;
  }

  .user-arrow {
    margin-left: 5px;
  }
}
</style>
