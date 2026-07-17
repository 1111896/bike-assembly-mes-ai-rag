<template>
  <view class="profile-page">
    <!-- 用户信息卡片 -->
    <view class="user-card">
      <view class="user-card-bg" />
      <view class="user-info">
        <view class="avatar-wrap">
          <image class="avatar" src="/static/icons/default-avatar.svg" mode="aspectFit" />
        </view>
        <view class="user-detail">
          <text class="nickname">{{ userStore.nickname || '用户' }}</text>
          <text class="username">账号：{{ userStore.username || '-' }}</text>
          <view class="role-tag" v-if="userStore.userInfo?.roleId">
            <text>{{ roleLabel }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 功能列表 -->
    <view class="menu-section">
      <!-- 第1组：账号信息 -->
      <view class="menu-group">
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('account')">
          <view class="menu-icon-wrap menu-icon-wrap--account">
            <image class="menu-icon" src="/static/icons/account.svg" mode="aspectFit" />
          </view>
          <text class="menu-label">账号信息</text>
          <view class="menu-right">
            <text class="menu-value">{{ userStore.username || '-' }}</text>
            <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
          </view>
        </view>
      </view>

      <!-- 第2组：帮助、关于、隐私 -->
      <view class="menu-group">
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('help')">
          <view class="menu-icon-wrap menu-icon-wrap--help">
            <image class="menu-icon" src="/static/icons/help.svg" mode="aspectFit" />
          </view>
          <text class="menu-label">使用帮助</text>
          <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
        </view>
        <view class="menu-divider" />
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('about')">
          <view class="menu-icon-wrap menu-icon-wrap--about">
            <image class="menu-icon" src="/static/icons/about.svg" mode="aspectFit" />
          </view>
          <text class="menu-label">关于我们</text>
          <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
        </view>
        <view class="menu-divider" />
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('privacy')">
          <view class="menu-icon-wrap menu-icon-wrap--privacy">
            <image class="menu-icon" src="/static/icons/privacy.svg" mode="aspectFit" />
          </view>
          <text class="menu-label">隐私政策</text>
          <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
        </view>
      </view>

      <!-- 第3组：版本信息 -->
      <view class="menu-group">
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('version')">
          <view class="menu-icon-wrap menu-icon-wrap--version">
            <image class="menu-icon" src="/static/icons/version.svg" mode="aspectFit" />
          </view>
          <text class="menu-label">版本信息</text>
          <view class="menu-right">
            <text class="menu-value">v1.0.0</text>
            <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
          </view>
        </view>
      </view>
    </view>

    <!-- 退出登录按钮 -->
    <view class="logout-section">
      <view class="logout-btn" hover-class="logout-btn--hover" @click="handleLogout">
        <text class="logout-text">退出登录</text>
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
import { onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { appLogoutApi } from '@/api/auth'
import { updateActiveTab } from '@/stores/tabBar'
import TabBar from '@/components/tab-bar/index.vue'

const userStore = useUserStore()

/** 角色标签 */
const roleLabel = computed(() => {
  const roleId = userStore.userInfo?.roleId
  if (roleId === 1) return '管理员'
  if (roleId === 2) return '操作员'
  return `角色 ${roleId}`
})

onShow(() => {
  updateActiveTab()
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
  }
})

/** 菜单项点击 */
function onTapItem(type: string): void {
  const titles: Record<string, string> = {
    account: '账号信息',
    help: '使用帮助',
    about: '关于我们',
    privacy: '隐私政策',
    version: '版本信息',
  }
  uni.showToast({ title: `${titles[type] || type} — 暂未开放`, icon: 'none', duration: 1500 })
}

/** 退出登录 */
async function handleLogout(): Promise<void> {
  const confirmed = await new Promise<boolean>((resolve) => {
    uni.showModal({
      title: '退出登录',
      content: '确定要退出当前账号吗？',
      confirmText: '退出登录',
      cancelText: '取消',
      confirmColor: '#F53F3F',
      success: (res) => { resolve(res.confirm) },
      fail: () => { resolve(false) },
    })
  })
  if (!confirmed) return

  // 先尝试调用服务端退出接口撤销 Refresh Token
  try {
    await appLogoutApi()
  } catch {
    // 服务端调用失败不影响本地退出
  }

  // 清理本地所有认证数据
  userStore.logout()
  uni.reLaunch({ url: '/pages/login/index' })
}
</script>

<style scoped>
.profile-page {
  min-height: 100vh;
  background: #f5f7fa;
  padding-bottom: constant(safe-area-inset-bottom);
  padding-bottom: env(safe-area-inset-bottom);
}

/* ========== 用户信息卡片 ========== */
.user-card {
  position: relative;
  overflow: hidden;
  padding-top: calc(env(safe-area-inset-top, 0rpx) + 32rpx);
  padding-bottom: 48rpx;
}

.user-card-bg {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 300rpx;
  background: linear-gradient(180deg, #2d63ff 0%, #5580ff 100%);
  border-radius: 0 0 40rpx 40rpx;
}

.user-info {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  padding: 0 36rpx;
  margin-top: 24rpx;
}

.avatar-wrap {
  flex-shrink: 0;
}

.avatar {
  width: 112rpx;
  height: 112rpx;
  border-radius: 50%;
  border: 3rpx solid rgba(255, 255, 255, 0.35);
  background: rgba(255, 255, 255, 0.15);
}

.user-detail {
  margin-left: 24rpx;
  display: flex;
  flex-direction: column;
}

.nickname {
  font-size: 38rpx;
  font-weight: 700;
  color: #ffffff;
  letter-spacing: 2rpx;
  line-height: 1.3;
}

.username {
  font-size: 24rpx;
  color: rgba(255, 255, 255, 0.7);
  margin-top: 8rpx;
}

.role-tag {
  display: inline-flex;
  align-self: flex-start;
  background: rgba(255, 255, 255, 0.2);
  padding: 6rpx 18rpx;
  border-radius: 20rpx;
  margin-top: 12rpx;
}

.role-tag text {
  font-size: 22rpx;
  color: #ffffff;
}

/* ========== 菜单列表 ========== */
.menu-section {
  padding: 24rpx 28rpx 0;
}

.menu-group {
  background: #ffffff;
  border-radius: 20rpx;
  margin-bottom: 16rpx;
  border: 1rpx solid #eef0f5;
  overflow: hidden;
}

.menu-item {
  display: flex;
  align-items: center;
  padding: 28rpx 24rpx;
  transition: background 0.15s ease;
}

.menu-item--hover {
  background: #f5f6f8;
}

.menu-divider {
  height: 1rpx;
  background: #f2f3f5;
  margin-left: 88rpx;
}

.menu-icon-wrap {
  width: 44rpx;
  height: 44rpx;
  border-radius: 12rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-right: 20rpx;
}

.menu-icon-wrap--account { background: #eef2ff; }
.menu-icon-wrap--help { background: #f0faf4; }
.menu-icon-wrap--about { background: #eff6ff; }
.menu-icon-wrap--privacy { background: #f3f0ff; }
.menu-icon-wrap--version { background: #f2f3f5; }

.menu-icon {
  width: 28rpx;
  height: 28rpx;
  flex-shrink: 0;
}

.menu-label {
  font-size: 28rpx;
  color: #1d2129;
  flex: 1;
  font-weight: 400;
}

.menu-right {
  display: flex;
  align-items: center;
}

.menu-value {
  font-size: 26rpx;
  color: #86909c;
  margin-right: 8rpx;
}

.menu-arrow {
  width: 28rpx;
  height: 28rpx;
  flex-shrink: 0;
  opacity: 0.35;
}

/* ========== 退出登录 ========== */
.logout-section {
  padding: 40rpx 28rpx 0;
}

.logout-btn {
  width: 100%;
  height: 96rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #ffffff;
  border-radius: 20rpx;
  border: 1rpx solid #fde2e2;
  transition: background 0.15s ease;
}

.logout-btn--hover {
  background: #fef5f5;
}

.logout-text {
  font-size: 28rpx;
  font-weight: 500;
  color: #f53f3f;
}

/* ========== 底部安全占位 ========== */
.bottom-placeholder {
  height: calc(120rpx + env(safe-area-inset-bottom, 0rpx));
}
</style>
