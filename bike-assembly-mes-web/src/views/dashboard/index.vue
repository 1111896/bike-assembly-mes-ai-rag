<template>
  <PageContainer
    class="dashboard-page"
    title="生产运营总览"
    description="集中查看系统核心数据与常用业务入口"
  >
    <template #header>
      <div class="dashboard-date">
        <el-icon><Calendar /></el-icon>
        <span>{{ currentDate }}</span>
      </div>
    </template>

    <section class="overview-banner">
      <div class="overview-copy">
        <span class="overview-eyebrow">MANUFACTURING EXECUTION SYSTEM</span>
        <h2>{{ greeting }}，{{ nickname }}</h2>
        <p>欢迎回到自行车装配 MES 管理平台，当前各项服务运行正常。</p>
        <div class="overview-statuses">
          <span><i class="status-dot" />系统在线</span>
          <span><el-icon><Connection /></el-icon>数据服务已连接</span>
        </div>
      </div>
      <div class="overview-visual" aria-hidden="true">
        <div class="visual-ring visual-ring--outer" />
        <div class="visual-ring visual-ring--inner" />
        <div class="visual-core">
          <el-icon><Setting /></el-icon>
        </div>
        <span class="visual-node visual-node--one" />
        <span class="visual-node visual-node--two" />
        <span class="visual-node visual-node--three" />
      </div>
    </section>

    <section class="dashboard-cards" v-loading="loading">
      <article
        v-for="card in statCards"
        :key="card.key"
        class="stat-card"
        :class="`stat-card--${card.tone}`"
      >
        <div class="stat-card-head">
          <span class="stat-icon">
            <component :is="card.icon" />
          </span>
          <span class="stat-badge">实时数据</span>
        </div>
        <div class="stat-info">
          <span class="stat-label">{{ card.label }}</span>
          <strong class="stat-value">{{ card.value }}</strong>
          <span class="stat-caption">当前系统记录总数</span>
        </div>
        <span class="stat-decoration" />
      </article>
    </section>

    <section class="dashboard-grid">
      <article class="dashboard-panel quick-panel">
        <div class="panel-header">
          <div>
            <span class="panel-kicker">QUICK ACCESS</span>
            <h3>快捷入口</h3>
          </div>
          <span class="panel-note">已按当前账号权限展示</span>
        </div>

        <div v-if="quickLinks.length" class="quick-links">
          <button
            v-for="(link, index) in quickLinks"
            :key="link.path"
            class="quick-link"
            type="button"
            @click="router.push(link.path)"
          >
            <span class="quick-icon" :class="`quick-icon--${index % 4}`">
              <component :is="link.icon || Grid" />
            </span>
            <span class="quick-copy">
              <strong>{{ link.name }}</strong>
              <small>进入业务模块</small>
            </span>
            <el-icon class="quick-arrow"><ArrowRight /></el-icon>
          </button>
        </div>

        <el-empty v-else description="暂无可用业务入口" :image-size="72" />
      </article>

      <article class="dashboard-panel system-panel">
        <div class="panel-header">
          <div>
            <span class="panel-kicker">SYSTEM PROFILE</span>
            <h3>系统信息</h3>
          </div>
          <span class="system-state"><i class="status-dot" />运行中</span>
        </div>

        <div class="system-list">
          <div class="system-item">
            <span class="system-item-icon"><Cpu /></span>
            <div>
              <small>系统名称</small>
              <strong>自行车装配 MES 系统</strong>
            </div>
          </div>
          <div class="system-item">
            <span class="system-item-icon"><CollectionTag /></span>
            <div>
              <small>当前版本</small>
              <strong>V2.3.0</strong>
            </div>
          </div>
          <div class="system-item">
            <span class="system-item-icon"><DataLine /></span>
            <div>
              <small>技术栈</small>
              <strong>Spring Boot + Vue 3 + Element Plus</strong>
            </div>
          </div>
          <div class="system-item">
            <span class="system-item-icon"><Menu /></span>
            <div>
              <small>可用模块</small>
              <strong>{{ menuCount }} 个业务页面</strong>
            </div>
          </div>
        </div>
      </article>
    </section>
  </PageContainer>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowRight,
  Box,
  Cpu,
  DataLine,
  Document,
  Grid,
  Monitor,
  User
} from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import { getSysUserList } from '@/api/sysUser'
import { getBaseItemList } from '@/api/baseItem'
import { getBaseEquipmentList } from '@/api/baseEquipment'
import { getProWorkOrderList } from '@/api/proWorkOrder'
import { usePermissionStore } from '@/stores/permission'
import { useUserStore } from '@/stores/user'
import type { MenuTreeNode } from '@/types/permission'

interface QuickLink {
  name: string
  path: string
  icon: string | null
}

const router = useRouter()
const permissionStore = usePermissionStore()
const userStore = useUserStore()
const loading = ref(true)

const stats = reactive({
  userCount: 0,
  itemCount: 0,
  equipmentCount: 0,
  orderCount: 0
})

const nickname = computed(() => userStore.nickname || '管理员')
const currentDate = computed(() => new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long'
}).format(new Date()))

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '早上好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const statCards = computed(() => [
  { key: 'user', label: '用户数量', value: stats.userCount, icon: User, tone: 'blue' },
  { key: 'item', label: '物料数量', value: stats.itemCount, icon: Box, tone: 'green' },
  { key: 'equipment', label: '设备数量', value: stats.equipmentCount, icon: Monitor, tone: 'amber' },
  { key: 'order', label: '工单数量', value: stats.orderCount, icon: Document, tone: 'rose' }
])

const allQuickLinks = computed(() => collectPageMenus(permissionStore.sidebarMenus))
const quickLinks = computed(() => allQuickLinks.value.filter((item) => item.path !== '/dashboard').slice(0, 6))
const menuCount = computed(() => allQuickLinks.value.length)

function collectPageMenus(nodes: MenuTreeNode[], parentPath = ''): QuickLink[] {
  return nodes.flatMap((node) => {
    const nodePath = node.path
      ? (node.path.startsWith('/') ? node.path : `${parentPath}/${node.path}`.replace(/\/+/g, '/'))
      : parentPath

    const current = node.menuType === 'C' && nodePath
      ? [{ name: node.menuName, path: nodePath, icon: node.icon }]
      : []

    const childParentPath = node.menuType === 'D' ? nodePath : parentPath
    return current.concat(collectPageMenus(node.children || [], childParentPath))
  })
}

function extractCount(data: any): number {
  if (Array.isArray(data)) return data.length
  if (Array.isArray(data?.records)) return Number(data.total ?? data.records.length)
  return Number(data?.total ?? 0)
}

onMounted(async () => {
  const requests = await Promise.allSettled([
    getSysUserList(),
    getBaseItemList(),
    getBaseEquipmentList(),
    getProWorkOrderList()
  ])

  if (requests[0].status === 'fulfilled') stats.userCount = extractCount(requests[0].value)
  if (requests[1].status === 'fulfilled') stats.itemCount = extractCount(requests[1].value)
  if (requests[2].status === 'fulfilled') stats.equipmentCount = extractCount(requests[2].value)
  if (requests[3].status === 'fulfilled') stats.orderCount = extractCount(requests[3].value)

  loading.value = false
})
</script>

<style scoped lang="scss">
.dashboard-date {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  color: var(--mes-text-secondary);
  font-size: 12px;
  background: #fff;
  border: 1px solid var(--mes-border);
  border-radius: 9px;
  box-shadow: var(--mes-shadow-xs);
}

.overview-banner {
  position: relative;
  display: flex;
  min-height: 190px;
  margin-bottom: 18px;
  padding: 28px 32px;
  overflow: hidden;
  align-items: center;
  justify-content: space-between;
  color: #fff;
  background:
    linear-gradient(110deg, rgb(17 42 78 / 98%), rgb(27 72 128 / 94%)),
    #163661;
  border: 1px solid rgb(255 255 255 / 8%);
  border-radius: var(--mes-radius-xl);
  box-shadow: 0 18px 42px rgb(30 64 175 / 14%);
}

.overview-banner::before {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgb(255 255 255 / 4%) 1px, transparent 1px),
    linear-gradient(90deg, rgb(255 255 255 / 4%) 1px, transparent 1px);
  background-size: 36px 36px;
  mask-image: linear-gradient(90deg, #000 0%, transparent 75%);
  content: '';
}

.overview-copy {
  position: relative;
  z-index: 2;
  max-width: 660px;
}

.overview-eyebrow,
.panel-kicker {
  display: block;
  color: #8ec5ff;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 1.8px;
}

.overview-copy h2 {
  margin: 10px 0 9px;
  color: #fff;
  font-size: clamp(24px, 2.3vw, 34px);
  font-weight: 700;
  letter-spacing: 0.2px;
}

.overview-copy p {
  color: #bdcce0;
  font-size: 14px;
  line-height: 1.8;
}

.overview-statuses {
  display: flex;
  flex-wrap: wrap;
  gap: 20px;
  margin-top: 22px;

  span {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    color: #e3edf9;
    font-size: 12px;
  }

  .el-icon {
    color: #93c5fd;
  }
}

.status-dot {
  display: inline-block;
  width: 8px;
  height: 8px;
  background: #4ade80;
  border-radius: 50%;
  box-shadow: 0 0 0 4px rgb(74 222 128 / 14%);
}

.overview-visual {
  position: relative;
  flex: 0 0 190px;
  width: 190px;
  height: 145px;
  margin-right: 30px;
}

.visual-ring,
.visual-core,
.visual-node {
  position: absolute;
  border-radius: 50%;
}

.visual-ring {
  border: 1px solid rgb(147 197 253 / 20%);
}

.visual-ring--outer {
  inset: -22px 0 0 18px;
  width: 168px;
  height: 168px;
}

.visual-ring--inner {
  top: 1px;
  left: 42px;
  width: 118px;
  height: 118px;
  border-style: dashed;
}

.visual-core {
  top: 30px;
  left: 70px;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 62px;
  height: 62px;
  color: #dbeafe;
  font-size: 28px;
  background: rgb(59 130 246 / 24%);
  border: 1px solid rgb(147 197 253 / 35%);
  box-shadow: 0 0 40px rgb(59 130 246 / 24%);
}

.visual-node {
  width: 10px;
  height: 10px;
  background: #60a5fa;
  box-shadow: 0 0 0 6px rgb(96 165 250 / 10%);
}

.visual-node--one {
  top: 5px;
  right: 16px;
}

.visual-node--two {
  right: 2px;
  bottom: 20px;
  background: #22d3ee;
}

.visual-node--three {
  bottom: 3px;
  left: 25px;
  background: #4ade80;
}

.dashboard-cards {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 18px;
}

.stat-card {
  position: relative;
  min-width: 0;
  min-height: 160px;
  padding: 20px;
  overflow: hidden;
  background: #fff;
  border: 1px solid var(--mes-border-light);
  border-radius: var(--mes-radius-lg);
  box-shadow: var(--mes-shadow-sm);
  transition: transform var(--mes-transition), box-shadow var(--mes-transition), border-color var(--mes-transition);
}

.stat-card:hover {
  border-color: #d7e2f0;
  box-shadow: var(--mes-shadow-md);
  transform: translateY(-3px);
}

.stat-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.stat-icon {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  font-size: 21px;
  border-radius: 12px;
}

.stat-badge {
  color: var(--mes-text-placeholder);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.4px;
}

.stat-info {
  display: flex;
  margin-top: 17px;
  flex-direction: column;
}

.stat-label {
  color: var(--mes-text-secondary);
  font-size: 13px;
}

.stat-value {
  margin-top: 3px;
  color: var(--mes-text-primary);
  font-size: 30px;
  font-weight: 750;
  line-height: 1.15;
  letter-spacing: -0.8px;
}

.stat-caption {
  margin-top: 5px;
  color: var(--mes-text-placeholder);
  font-size: 11px;
}

.stat-decoration {
  position: absolute;
  right: -20px;
  bottom: -32px;
  width: 94px;
  height: 94px;
  border: 18px solid currentColor;
  border-radius: 50%;
  opacity: 0.045;
}

.stat-card--blue {
  color: #2563eb;

  .stat-icon {
    color: #2563eb;
    background: #eff6ff;
  }
}

.stat-card--green {
  color: #16a34a;

  .stat-icon {
    color: #16a34a;
    background: #f0fdf4;
  }
}

.stat-card--amber {
  color: #d97706;

  .stat-icon {
    color: #d97706;
    background: #fffbeb;
  }
}

.stat-card--rose {
  color: #e11d48;

  .stat-icon {
    color: #e11d48;
    background: #fff1f2;
  }
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(320px, 0.65fr);
  gap: 18px;
}

.dashboard-panel {
  min-width: 0;
  padding: 22px;
  background: #fff;
  border: 1px solid var(--mes-border-light);
  border-radius: var(--mes-radius-lg);
  box-shadow: var(--mes-shadow-sm);
}

.panel-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;

  h3 {
    margin-top: 5px;
    color: var(--mes-text-primary);
    font-size: 17px;
    font-weight: 700;
  }
}

.panel-kicker {
  color: #7c8da3;
}

.panel-note {
  color: var(--mes-text-placeholder);
  font-size: 11px;
}

.quick-links {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.quick-link {
  display: flex;
  min-width: 0;
  align-items: center;
  padding: 13px;
  text-align: left;
  background: #fff;
  border: 1px solid var(--mes-border-light);
  border-radius: 11px;
  cursor: pointer;
  transition: border-color var(--mes-transition-fast), background-color var(--mes-transition-fast), transform var(--mes-transition-fast);
}

.quick-link:hover {
  background: var(--mes-bg-soft);
  border-color: #ccd9e8;
  transform: translateY(-1px);

  .quick-arrow {
    color: var(--mes-primary);
    transform: translateX(2px);
  }
}

.quick-icon {
  display: inline-flex;
  flex: 0 0 38px;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  color: #2563eb;
  font-size: 18px;
  background: #eff6ff;
  border-radius: 10px;
}

.quick-icon--1 {
  color: #059669;
  background: #ecfdf5;
}

.quick-icon--2 {
  color: #d97706;
  background: #fffbeb;
}

.quick-icon--3 {
  color: #7c3aed;
  background: #f5f3ff;
}

.quick-copy {
  display: flex;
  min-width: 0;
  margin-left: 11px;
  flex: 1;
  flex-direction: column;

  strong {
    overflow: hidden;
    color: var(--mes-text-primary);
    font-size: 13px;
    font-weight: 600;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  small {
    margin-top: 4px;
    color: var(--mes-text-placeholder);
    font-size: 10px;
  }
}

.quick-arrow {
  flex: 0 0 auto;
  margin-left: 8px;
  color: #b2bfce;
  font-size: 13px;
  transition: color var(--mes-transition-fast), transform var(--mes-transition-fast);
}

.system-state {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 6px 9px;
  color: #15803d;
  font-size: 11px;
  font-weight: 600;
  background: #f0fdf4;
  border: 1px solid #dcfce7;
  border-radius: 999px;
}

.system-list {
  display: grid;
  gap: 9px;
}

.system-item {
  display: flex;
  min-width: 0;
  align-items: center;
  padding: 12px;
  background: #f8fafc;
  border: 1px solid #eef2f6;
  border-radius: 10px;
}

.system-item-icon {
  display: inline-flex;
  flex: 0 0 36px;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  color: #47709f;
  font-size: 17px;
  background: #fff;
  border: 1px solid #e5ebf2;
  border-radius: 9px;
}

.system-item > div {
  display: flex;
  min-width: 0;
  margin-left: 11px;
  flex-direction: column;

  small {
    color: var(--mes-text-placeholder);
    font-size: 10px;
  }

  strong {
    margin-top: 3px;
    overflow: hidden;
    color: var(--mes-text-primary);
    font-size: 12px;
    font-weight: 600;
    line-height: 1.35;
    text-overflow: ellipsis;
  }
}

@media (max-width: 1280px) {
  .dashboard-cards {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 980px) {
  .overview-visual {
    display: none;
  }

  .dashboard-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .overview-banner {
    min-height: 0;
    padding: 24px 20px;
  }

  .overview-statuses {
    gap: 12px;
  }

  .dashboard-cards,
  .quick-links {
    grid-template-columns: 1fr;
  }

  .panel-header {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
