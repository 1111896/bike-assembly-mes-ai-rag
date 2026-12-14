<template>
  <div class="layout-container" :class="{ 'is-sidebar-collapsed': collapsed, 'is-production-screen': route.path === '/dashboard', 'is-ai-workbench': isAiWorkbench }">
    <aside v-if="!isAiWorkbench" class="layout-aside">
      <button class="brand" type="button" aria-label="返回系统首页" @click="goHome">
        <span class="brand-mark" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none"><path d="m4 17 4-10 4 10 4-10 4 10M6 13h12" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" /></svg></span>
        <span class="brand-copy">
          <strong>自行车装配 MES</strong>
          <small>MANUFACTURING WORKSPACE</small>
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

    <el-drawer v-model="businessMenuOpen" title="业务导航" direction="ltr" size="min(320px, 88vw)" class="ai-business-drawer">
      <el-menu :default-active="activeMenu" :unique-opened="true" router @select="businessMenuOpen = false"><SidebarMenuItem v-for="menu in sidebarMenus" :key="menu.menuId" :menu="menu" /></el-menu>
    </el-drawer>
    <section class="layout-shell">
      <header class="layout-header">
        <div class="header-left">
          <el-button class="collapse-button" :aria-label="isAiWorkbench ? '切换业务模块' : collapsed ? '展开业务导航' : '收起业务导航'" :aria-expanded="isAiWorkbench ? businessMenuOpen : !collapsed" text circle @click="toggleSidebar">
            <el-icon :size="19">
              <Expand v-if="collapsed" />
              <Fold v-else />
            </el-icon><span v-if="isAiWorkbench" class="business-switch-label">切换业务模块</span>
          </el-button>

          <div class="header-title-group">
            <div class="breadcrumb-line">
              <span>MES 工作台</span>
              <el-icon><ArrowRight /></el-icon>
              <strong>{{ currentTitle }}</strong>
            </div>

          </div>
        </div>

        <div class="header-right">
          <button v-if="isAiWorkbench" class="ai-theme-toggle" type="button"
            :aria-label="isDark ? '切换为浅色模式' : '切换为深色模式'"
            :title="isDark ? '切换为浅色模式' : '切换为深色模式'" :aria-pressed="isDark" @click="toggleTheme">
            <el-icon :size="16"><Sunny v-if="isDark" /><Moon v-else /></el-icon>
            <span>{{ isDark ? '浅色' : '深色' }}</span>
          </button>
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
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import SidebarMenuItem from './SidebarMenuItem.vue'
import { useAiWorkbenchTheme } from '@/composables/useAiTheme'
import { authStorage } from '@/utils/authStorage'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const permissionStore = usePermissionStore()

const isAiWorkbench = computed(() => route.path.replace(/\/$/, '') === '/ai')
const { isDark, toggleTheme } = useAiWorkbenchTheme(isAiWorkbench)
const collapsed = ref(isAiWorkbench.value)
const businessMenuOpen = ref(false)
let businessSidebarCollapsed = window.innerWidth < 1180
watch(isAiWorkbench, (value, previous) => {
  businessMenuOpen.value = false
  if (value) { businessSidebarCollapsed = collapsed.value; collapsed.value = true }
  else if (previous) collapsed.value = businessSidebarCollapsed
})
watch(() => route.fullPath, () => { businessMenuOpen.value = false })
let hasInitializedResponsive = false

const activeMenu = computed(() => route.path)
const currentTitle = computed(() => String(route.meta.title || '工作台'))
const nickname = computed(() => userStore.nickname)
const username = computed(() => userStore.username)
const sidebarMenus = computed(() => permissionStore.sidebarMenus)
const avatarText = computed(() => (nickname.value || username.value || '用').trim().slice(0, 1).toUpperCase())

function syncResponsiveState() {
  if (!hasInitializedResponsive) {
    collapsed.value = isAiWorkbench.value || window.innerWidth < 1180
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
  if (isAiWorkbench.value) businessMenuOpen.value = !businessMenuOpen.value
  else collapsed.value = !collapsed.value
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
  const refreshToken = authStorage.getItem('refreshToken')
  userStore.logout()
  permissionStore.resetPermission()
  ElMessage.success('已退出登录')
  router.replace('/login')

  try {
    const { revokeWebSession } = await import('@/utils/logoutSession')
    await revokeWebSession(refreshToken)
  } catch {
    /* 后端登出失败或超时不影响已经完成的本地退出 */
  }
}
</script>

<style scoped lang="scss">
.layout-container { display: flex; width: 100%; height: 100vh; height: 100dvh; min-width: 0; overflow: hidden; background: var(--mes-bg-page); }
.layout-aside { z-index: 20; display: flex; flex: 0 0 var(--mes-sidebar-width); width: var(--mes-sidebar-width); min-width: 0; flex-direction: column; background: #f7f9f7; border-right: 1px solid #e7ece7; transition: width .2s, flex-basis .2s; overflow: hidden; }
.brand { display: flex; align-items: center; height: var(--mes-header-height); flex-shrink: 0; width: 100%; padding: 0 19px; border: 0; background: transparent; text-align: left; cursor: pointer; }
.brand-mark { display: grid; place-items: center; flex: 0 0 32px; height: 32px; width: 32px; color: #4c7d64; background: #e8f0e8; border: 1px solid #dce7db; border-radius: 10px; }
.brand-mark svg { width: 23px; height: 23px; }
.brand-copy { display: flex; min-width: 0; margin-left: 10px; overflow: hidden; flex-direction: column; white-space: nowrap; }
.brand-copy strong { font-size: 14px; font-weight: 650; color: #3d4d3e; }
.brand-copy small { margin-top: 3px; font-size: 7px; letter-spacing: 1.2px; color: #a0ad9c; }
.sidebar-section-label { padding: 24px 23px 10px; color: #a0ad9a; font-size: 10px; letter-spacing: 1px; white-space: nowrap; }
.sidebar-menu-scroll { flex: 1; min-height: 0; padding: 0 10px 16px; overflow: auto; scrollbar-width: thin; }
:deep(.el-menu) { background: transparent; border-right: 0; width: 100%; }
:deep(.el-menu--collapse) { width: 44px; }
:deep(.el-menu-item), :deep(.el-sub-menu__title) { height: 42px; line-height: 42px; margin: 4px 0; padding-right: 12px; border-radius: 8px; color: #788774; font-size: 13px; }
:deep(.el-menu-item .el-icon), :deep(.el-sub-menu__title .el-icon) { color: #91a08b; font-size: 18px; margin-right: 10px; width: 20px; }
:deep(.el-menu-item:hover), :deep(.el-sub-menu__title:hover) { background: #eef3eb; color: #4b7050; }
:deep(.el-menu-item.is-active) { background: #e5eee1; color: #427447; font-weight: 600; }
:deep(.el-menu-item.is-active .el-icon) { color: #4e8151; }
:deep(.el-sub-menu .el-menu-item) { min-width: 0; padding-left: 48px !important; font-size: 12px; }
.sidebar-footer { display: flex; align-items: center; gap: 10px; margin: 0 18px 18px; padding: 14px 4px 0; border-top: 1px solid #e7ece2; white-space: nowrap; }
.status-dot { display: inline-block; flex: 0 0 6px; width: 6px; height: 6px; background: #75a36c; border-radius: 50%; }
.sidebar-footer-copy { display: flex; flex-direction: column; overflow: hidden; }
.sidebar-footer-copy strong { color: #8b9a80; font-size: 10px; font-weight: 500; }
.sidebar-footer-copy small { color: #b0bca6; font-size: 9px; margin-top: 3px; }
.layout-shell { display: flex; flex: 1; min-width: 0; min-height: 0; flex-direction: column; }
.layout-header { z-index: 10; display: flex; align-items: center; justify-content: space-between; flex: 0 0 var(--mes-header-height); height: var(--mes-header-height); padding: 0 25px; border-bottom: 1px solid #edf0e8; background: #fff; }
.header-left, .header-right { display: flex; align-items: center; min-width: 0; }
.collapse-button { flex-shrink: 0; margin-right: 15px; color: #95a18b; }
.collapse-button:hover { color: #537a4c; background: #f4f7ef; }
.header-title-group { min-width: 0; }
.breadcrumb-line { display: flex; align-items: center; min-width: 0; color: #a9b19f; font-size: 11px; white-space: nowrap; }
.breadcrumb-line .el-icon { margin: 0 10px; font-size: 9px; }
.breadcrumb-line strong { color: #6c7f5e; font-size: 12px; font-weight: 500; overflow: hidden; text-overflow: ellipsis; }
.header-right { gap: 22px; margin-left: 15px; }
.header-status { display: flex; align-items: center; gap: 7px; font-size: 10px; color: #9cab8f; }
.user-menu-trigger { display: flex; align-items: center; padding: 4px; border: 0; border-radius: 8px; color: inherit; background: transparent; cursor: pointer; }
.user-menu-trigger:hover { background: #f6f8f1; }
.user-avatar { display: grid; place-items: center; flex-shrink: 0; width: 30px; height: 30px; border: 1px solid #e6ecdc; border-radius: 50%; background: #f0f4e9; color: #7c9466; font-size: 12px; font-weight: 600; }
.user-copy { display: flex; flex-direction: column; min-width: 0; margin: 0 10px; text-align: left; }
.user-copy strong { max-width: 110px; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; color: #778b62; font-size: 11px; font-weight: 500; }
.user-copy small { display: none; }
.user-arrow { color: #a8b69b; font-size: 10px; }
.layout-main { flex: 1; min-width: 0; min-height: 0; padding: 24px; overflow-x: hidden; overflow-y: auto; background: var(--mes-bg-page); }
.is-production-screen .layout-main { padding: 0; }
.is-ai-workbench .layout-main { padding: 0; overflow: hidden; background: #fff; }
.is-sidebar-collapsed {
  .layout-aside { flex-basis: var(--mes-sidebar-collapsed-width); width: var(--mes-sidebar-collapsed-width); }
  .brand { justify-content: center; padding: 0; }
  .brand-copy, .sidebar-section-label, .sidebar-footer-copy { display: none; }
  .sidebar-menu-scroll { padding: 20px 10px 16px; }
  .sidebar-footer { justify-content: center; margin: 0 20px 20px; padding-top: 16px; }
  :deep(.el-menu-item), :deep(.el-sub-menu__title) { justify-content: center; padding: 0 !important; }
  :deep(.el-menu-item .el-icon), :deep(.el-sub-menu__title .el-icon) { margin: 0; }
}
.page-fade-enter-active, .page-fade-leave-active { transition: opacity .14s ease; }
.page-fade-enter-from, .page-fade-leave-to { opacity: 0; }
@media (max-width: 900px) { .layout-header { padding: 0 15px; } .layout-main { padding: 16px; } .header-status { display: none; } }
@media (max-width: 640px) { .layout-main { padding: 12px; } .user-copy, .header-title-group { display: none; } }
@media (prefers-reduced-motion: reduce) { .layout-aside, .page-fade-enter-active, .page-fade-leave-active { transition: none; } }
.is-ai-workbench{--mes-text-primary:#262a28;--mes-text-secondary:#747c73;--mes-border-color:#e7e9e5;--mes-bg-card:#fff;--el-color-primary:#303630;--el-color-primary-light-3:#626b60;--el-color-primary-light-5:#91998e;--el-color-primary-light-7:#c7cec2;--el-color-primary-light-8:#e1e5dd;--el-color-primary-light-9:#f1f3ee;--el-color-primary-dark-2:#20261e}
.is-ai-workbench .layout-header{min-height:54px;height:54px;background:#fff;border-bottom:1px solid #e7e9e5;padding:0 28px}
.is-ai-workbench .collapse-button{width:auto;gap:8px;border-radius:5px;padding:6px 8px;color:#686f66}
.business-switch-label{font-size:12px}
.ai-theme-toggle{display:inline-flex;align-items:center;justify-content:center;gap:7px;min-width:66px;min-height:34px;padding:6px 10px;border:1px solid var(--ai-line,#e6e5df);border-radius:5px;background:transparent;color:var(--ai-text,#596254);font:inherit;font-size:12px;cursor:pointer}
.ai-theme-toggle:hover{background:var(--ai-hover,#f4f2ee);color:var(--ai-ink,#262722)}
.ai-theme-toggle:focus-visible{outline:2px solid var(--ai-accent,#b34c37);outline-offset:3px}
@media(max-width:640px){.is-ai-workbench .header-right{gap:12px;margin-left:8px}.ai-theme-toggle{min-height:36px;min-width:36px;padding:8px}.ai-theme-toggle>span{display:none}}
.is-ai-workbench .breadcrumb-line strong,.is-ai-workbench .user-copy strong{color:#60685c}
.is-ai-workbench .header-status{display:none}
.is-ai-workbench .user-avatar{background:#eeefe9;border-color:#e1e5dc;color:#626d59}
:global(.ai-business-drawer .el-menu){border-right:0}
@media(max-width:640px){.is-ai-workbench .layout-header{padding:0 13px}.business-switch-label{font-size:12px}}
</style>
