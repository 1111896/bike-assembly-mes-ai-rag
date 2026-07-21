<template>
  <view class="home-page">
    <!-- 顶部欢迎区域 -->
    <view class="header-area">
      <view class="header-content">
        <text class="greeting-text">{{ greetingText }}</text>
        <view class="user-row">
          <text class="user-name">{{ userStore.nickname || userStore.username || '用户' }}</text>
          <view class="scope-tag" :class="hasAllDataScope() ? 'scope-all' : 'scope-self'">
            <view class="scope-dot" />
            <text>{{ hasAllDataScope() ? '全部数据' : '我的数据' }}</text>
          </view>
        </view>
        <text class="welcome-subtitle">自行车组装生产执行系统</text>
      </view>
      <!-- 装饰圆 -->
      <view class="deco-circle deco-1" />
      <view class="deco-circle deco-2" />
    </view>

    <!-- 功能区域 -->
    <view class="section-area">
      <view class="section-header">
        <view class="section-title-bar" />
        <text class="section-title">常用功能</text>
      </view>

      <!-- 功能卡片 3x2 网格 -->
      <view class="func-grid">
        <view
          v-for="item in menuItems"
          :key="item.key"
          class="func-card"
          hover-class="func-card--hover"
          :hover-stay-time="60"
          @click="onMenuClick(item)"
        >
          <view class="func-icon-wrap" :style="{ backgroundColor: item.iconBg }">
            <image class="func-icon" :src="item.iconSrc" mode="aspectFit" />
          </view>
          <view class="func-info">
            <text class="func-title">{{ item.title }}</text>
            <text class="func-desc">{{ item.desc }}</text>
          </view>
        </view>

        <!-- 无权限提示 -->
        <view v-if="menuItems.length === 0 && allMenuItems.length > 0" class="empty-state">
          <image class="empty-state-icon" src="/static/icons/lock.svg" mode="aspectFit" />
          <text class="empty-state-title">暂无可用功能</text>
          <text class="empty-state-desc">您的账号尚未分配操作权限，请联系管理员</text>
        </view>
      </view>
    </view>

    <!-- 底部安全占位 -->
    <view class="bottom-placeholder" />

    <!-- 自定义底部导航栏 -->
    <TabBar />
  </view>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { onShow, onHide } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { updateActiveTab } from '@/stores/tabBar'
import { hasPermission, hasAllDataScope } from '@/utils/permission'
import TabBar from '@/components/tab-bar/index.vue'

const userStore = useUserStore()

let lastRefreshTime = 0
const REFRESH_INTERVAL = 60_000

/** 问候语 */
const greetingText = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了，注意休息'
  if (hour < 9) return '早上好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

/** 功能入口数据 */
interface MenuItem {
  key: string
  iconSrc: string
  iconBg: string
  title: string
  desc: string
  permission: string
}

const iconBasePath = '/static/icons/'

const allMenuItems: MenuItem[] = [
  {
    key: 'workOrder', iconSrc: iconBasePath + 'work-order.svg', iconBg: '#eef2ff',
    title: '我的工单', desc: '查看与处理生产工单', permission: 'app:work-order:view',
  },
  {
    key: 'workProcess', iconSrc: iconBasePath + 'work-process.svg', iconBg: '#eff6ff',
    title: '工序报工', desc: '生产工序进度上报', permission: 'app:work-process:view',
  },
  {
    key: 'inspection', iconSrc: iconBasePath + 'inspection.svg', iconBg: '#f0faf4',
    title: '质量检验', desc: '质检结果录入与查询', permission: 'app:inspection:view',
  },
  {
    key: 'andon', iconSrc: iconBasePath + 'andon.svg', iconBg: '#fff7ed',
    title: '安灯告警', desc: '异常事件快速上报', permission: 'app:andon:view',
  },
  {
    key: 'repair', iconSrc: iconBasePath + 'repair.svg', iconBg: '#f3f0ff',
    title: '设备报修', desc: '设备故障报修处理', permission: 'app:repair:view',
  },
  {
    key: 'inventory', iconSrc: iconBasePath + 'inventory.svg', iconBg: '#fef3f2',
    title: '库存查询', desc: '物料库存实时查询', permission: 'app:inventory:view',
  },
]

const menuItems = computed<MenuItem[]>(() =>
  allMenuItems.filter((item) => hasPermission(item.permission)),
)

onShow(async () => {
  updateActiveTab()
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  const now = Date.now()
  if (now - lastRefreshTime > REFRESH_INTERVAL) {
    lastRefreshTime = now
    try {
      await userStore.refreshProfile()
    } catch {
      uni.showToast({ title: '权限信息加载失败，部分功能可能不可用', icon: 'none', duration: 2000 })
    }
  }
})

onHide(() => {
  lastRefreshTime = 0
})

function onMenuClick(item: MenuItem): void {
  const routeMap: Record<string, string> = {
    workOrder: '/pages/work-order/index',
    workProcess: '/pages/work-process/index',
    inspection: '/pages/inspection/index',
    andon: '/pages/andon/index',
    repair: '/pages/repair/index',
    inventory: '/pages/inventory/index',
  }

  const url = routeMap[item.key]
  if (url) {
    uni.navigateTo({ url })
  } else {
    uni.showToast({ title: `${item.title} — 功能开发中`, icon: 'none' })
  }
}
</script>

<style scoped>
.home-page {
  min-height: 100vh;
  background: #f5f7fa;
  padding-bottom: constant(safe-area-inset-bottom);
  padding-bottom: env(safe-area-inset-bottom);
}

/* ========== 顶部欢迎区域 ========== */
.header-area {
  position: relative;
  background: #2d63ff;
  padding: 0 32rpx 56rpx;
  padding-top: calc(env(safe-area-inset-top, 0rpx) + 24rpx);
  overflow: hidden;
}

.header-content {
  position: relative;
  z-index: 2;
}

.greeting-text {
  font-size: 26rpx;
  color: rgba(255, 255, 255, 0.75);
  letter-spacing: 1rpx;
}

.user-row {
  display: flex;
  align-items: center;
  margin-top: 12rpx;
}

.user-name {
  font-size: 40rpx;
  font-weight: 700;
  color: #ffffff;
  letter-spacing: 2rpx;
  line-height: 1.3;
}

.scope-tag {
  display: flex;
  align-items: center;
  margin-left: 16rpx;
  padding: 6rpx 16rpx;
  border-radius: 20rpx;
  font-size: 22rpx;
  color: #ffffff;
  flex-shrink: 0;
}

.scope-all {
  background: rgba(255, 255, 255, 0.2);
}

.scope-self {
  background: rgba(255, 255, 255, 0.12);
}

.scope-dot {
  width: 10rpx;
  height: 10rpx;
  border-radius: 50%;
  background: #ffffff;
  margin-right: 8rpx;
  flex-shrink: 0;
}

.welcome-subtitle {
  display: block;
  font-size: 24rpx;
  color: rgba(255, 255, 255, 0.6);
  margin-top: 16rpx;
  letter-spacing: 1rpx;
}

/* 装饰圆形 */
.deco-circle {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.05);
  pointer-events: none;
}

.deco-1 {
  width: 220rpx;
  height: 220rpx;
  top: -70rpx;
  right: -50rpx;
}

.deco-2 {
  width: 140rpx;
  height: 140rpx;
  bottom: 32rpx;
  right: 32rpx;
  background: rgba(255, 255, 255, 0.035);
}

/* ========== 功能区域 ========== */
.section-area {
  padding: 0 28rpx;
  margin-top: -20rpx;
  position: relative;
  z-index: 3;
}

.section-header {
  display: flex;
  align-items: center;
  padding: 36rpx 4rpx 20rpx;
}

.section-title-bar {
  width: 6rpx;
  height: 28rpx;
  background: #2d63ff;
  border-radius: 3rpx;
  margin-right: 14rpx;
  flex-shrink: 0;
}

.section-title {
  font-size: 32rpx;
  font-weight: 600;
  color: #1d2129;
}

/* 3列2行 功能网格 */
.func-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 16rpx;
}

.func-card {
  width: calc((100% - 32rpx) / 3);
  background: #ffffff;
  border-radius: 20rpx;
  padding: 28rpx 12rpx 24rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  box-sizing: border-box;
  border: 1rpx solid #eef0f5;
  transition: all 0.15s ease;
}

.func-card--hover {
  background: #f8f9fc;
  transform: scale(0.96);
}

.func-icon-wrap {
  width: 84rpx;
  height: 84rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 16rpx;
}

.func-icon {
  width: 44rpx;
  height: 44rpx;
}

.func-info {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
}

.func-title {
  font-size: 26rpx;
  font-weight: 600;
  color: #1d2129;
  text-align: center;
  line-height: 1.3;
}

.func-desc {
  font-size: 20rpx;
  color: #86909c;
  margin-top: 6rpx;
  text-align: center;
  line-height: 1.4;
}

/* ========== 无权限空状态 ========== */
.empty-state {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 80rpx 0;
}

.empty-state-icon {
  width: 80rpx;
  height: 80rpx;
  opacity: 0.25;
  margin-bottom: 24rpx;
}

.empty-state-title {
  font-size: 28rpx;
  font-weight: 600;
  color: #4e5969;
  margin-bottom: 10rpx;
}

.empty-state-desc {
  font-size: 24rpx;
  color: #86909c;
  text-align: center;
  padding: 0 40rpx;
  line-height: 1.5;
}

/* ========== 底部安全占位 ========== */
.bottom-placeholder {
  height: calc(120rpx + env(safe-area-inset-bottom, 0rpx));
}
</style>
