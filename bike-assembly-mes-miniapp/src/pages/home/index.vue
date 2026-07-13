<template>
  <view class="home-page">
    <!-- 顶部栏 -->
    <view class="top-bar">
      <view class="top-bar-left">
        <text class="top-bar-title">自行车组装 MES</text>
      </view>
      <view class="top-bar-right">
        <text class="top-bar-user">{{ userStore.nickname }}</text>
      </view>
    </view>

    <!-- 欢迎区 -->
    <view class="welcome-section">
      <text class="welcome-text">👋 欢迎，{{ userStore.nickname }}</text>
      <text class="welcome-sub">今日工作，安全第一</text>
    </view>

    <!-- 功能入口 -->
    <view class="menu-grid">
      <view
        v-for="item in menuItems"
        :key="item.key"
        class="menu-card"
        @click="onMenuClick(item)"
      >
        <text class="menu-icon">{{ item.icon }}</text>
        <text class="menu-title">{{ item.title }}</text>
        <text class="menu-desc">{{ item.desc }}</text>
      </view>
    </view>

    <!-- 退出登录 -->
    <view class="logout-section">
      <button class="logout-btn" @click="handleLogout">退出登录</button>
    </view>
  </view>
</template>

<script setup lang="ts">
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

/** 功能入口数据 */
interface MenuItem {
  key: string
  icon: string
  title: string
  desc: string
}

const menuItems: MenuItem[] = [
  { key: 'workOrder', icon: '📋', title: '我的工单', desc: '查看与处理生产工单' },
  { key: 'workProcess', icon: '🔧', title: '工序报工', desc: '生产工序进度上报' },
  { key: 'inspection', icon: '✅', title: '质量检验', desc: '质检结果录入与查询' },
  { key: 'andon', icon: '🚨', title: '安灯告警', desc: '异常事件快速上报' },
  { key: 'repair', icon: '🔩', title: '设备报修', desc: '设备故障报修处理' },
  { key: 'inventory', icon: '📦', title: '库存查询', desc: '物料库存实时查询' },
]

/**
 * 每次进入首页时校验登录状态。
 */
onShow(() => {
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
  }
})

/** 点击功能入口 */
function onMenuClick(item: MenuItem): void {
  uni.showToast({
    title: `${item.title} — 功能开发中`,
    icon: 'none',
    duration: 1500,
  })
}

/** 退出登录 */
function handleLogout(): void {
  uni.showModal({
    title: '退出登录',
    content: '确定要退出当前账号吗？',
    success: (res) => {
      if (res.confirm) {
        userStore.logout()
        uni.reLaunch({ url: '/pages/login/index' })
      }
    },
  })
}
</script>

<style scoped>
.home-page {
  min-height: 100vh;
  background: #f0f2f5;
  padding-bottom: env(safe-area-inset-bottom);
}

/* 顶部栏 */
.top-bar {
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #2d63ff;
  padding: 0 32rpx;
  height: 96rpx;
  /* 适配状态栏 */
  padding-top: env(safe-area-inset-top, 0);
}

.top-bar-left {
  display: flex;
  align-items: center;
}

.top-bar-title {
  font-size: 34rpx;
  font-weight: 700;
  color: #ffffff;
}

.top-bar-user {
  font-size: 26rpx;
  color: rgba(255, 255, 255, 0.9);
}

/* 欢迎区 */
.welcome-section {
  background: #2d63ff;
  padding: 24rpx 32rpx 40rpx;
}

.welcome-text {
  font-size: 36rpx;
  font-weight: 600;
  color: #ffffff;
}

.welcome-sub {
  display: block;
  font-size: 26rpx;
  color: rgba(255, 255, 255, 0.7);
  margin-top: 12rpx;
}

/* 功能入口网格 */
.menu-grid {
  display: flex;
  flex-wrap: wrap;
  padding: 32rpx 20rpx;
  justify-content: space-between;
}

.menu-card {
  width: calc(50% - 20rpx);
  background: #ffffff;
  border-radius: 16rpx;
  padding: 36rpx 28rpx;
  margin-bottom: 24rpx;
  box-shadow: 0 2rpx 16rpx rgba(0, 0, 0, 0.04);
  box-sizing: border-box;
  display: flex;
  flex-direction: column;
}

.menu-card:active {
  background: #f7f8fa;
}

.menu-icon {
  font-size: 52rpx;
  margin-bottom: 16rpx;
}

.menu-title {
  font-size: 30rpx;
  font-weight: 600;
  color: #1a2332;
  margin-bottom: 8rpx;
}

.menu-desc {
  font-size: 24rpx;
  color: #8492a6;
  line-height: 1.5;
}

/* 退出登录 */
.logout-section {
  padding: 32rpx 40rpx;
}

.logout-btn {
  width: 100%;
  height: 88rpx;
  line-height: 88rpx;
  background: #ffffff;
  color: #e74c3c;
  font-size: 30rpx;
  border-radius: 12rpx;
  border: 2rpx solid #e74c3c;
}

.logout-btn::after {
  border: none;
}

.logout-btn:active {
  background: #fef0ef;
}
</style>
