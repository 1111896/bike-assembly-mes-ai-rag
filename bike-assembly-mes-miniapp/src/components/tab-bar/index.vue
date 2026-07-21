<template>
  <view class="tab-bar">
    <view class="tab-bar-bg" />

    <!-- 首页 -->
    <view
      class="tab-item"
      hover-class="tab-item--hover"
      @click="switchTo(0)"
    >
      <image
        class="tab-icon"
        :src="activeTabIndex === 0 ? '/static/icons/home-active.svg' : '/static/icons/home.svg'"
        mode="aspectFit"
      />
      <text class="tab-text" :class="{ 'tab-text--active': activeTabIndex === 0 }">首页</text>
    </view>

    <!-- 中间扫码按钮 -->
    <view class="tab-item tab-item--center">
      <view class="scan-btn" hover-class="scan-btn--hover" @click="handleScan">
        <image class="scan-icon" src="/static/icons/scan.svg" mode="aspectFit" />
      </view>
      <text class="tab-text tab-text--scan">扫码</text>
    </view>

    <!-- 我的 -->
    <view
      class="tab-item"
      hover-class="tab-item--hover"
      @click="switchTo(1)"
    >
      <image
        class="tab-icon"
        :src="activeTabIndex === 1 ? '/static/icons/profile-active.svg' : '/static/icons/profile.svg'"
        mode="aspectFit"
      />
      <text class="tab-text" :class="{ 'tab-text--active': activeTabIndex === 1 }">我的</text>
    </view>
  </view>
</template>

<script setup lang="ts">
import { activeTabIndex, switchToTab } from '@/stores/tabBar'

/** 防重复扫码 */
let isScanning = false

function switchTo(index: number): void {
  switchToTab(index)
}

function handleScan(): void {
  if (isScanning) return
  isScanning = true

  uni.scanCode({
    onlyFromCamera: true,
    scanType: ['barCode'],
    success: (res) => {
      const barcode = String(res.result)
      uni.showModal({
        title: '扫码结果',
        content: `条码内容：${barcode}`,
        confirmText: '复制条码',
        cancelText: '关闭',
        success: (modalRes) => {
          if (modalRes.confirm) {
            uni.setClipboardData({
              data: barcode,
              success: () => {
                uni.showToast({ title: '已复制', icon: 'success', duration: 1500 })
              },
            })
          }
        },
      })
    },
    fail: (err) => {
      if (!err.errMsg?.includes('cancel')) {
        uni.showToast({ title: '扫码失败，请重试', icon: 'none', duration: 2000 })
      }
    },
    complete: () => {
      isScanning = false
    },
  })
}
</script>

<style scoped>
.tab-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  display: flex;
  align-items: flex-end;
  justify-content: space-around;
  height: calc(100rpx + env(safe-area-inset-bottom, 0rpx));
  padding-bottom: env(safe-area-inset-bottom, 0rpx);
  z-index: 999;
}

.tab-bar-bg {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: #ffffff;
  border-top: 1rpx solid #eef0f5;
  box-shadow: 0 -2rpx 12rpx rgba(0, 0, 0, 0.03);
}

.tab-item {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  flex: 1;
  height: 100rpx;
}

.tab-item--hover {
  opacity: 0.7;
}

.tab-icon {
  width: 44rpx;
  height: 44rpx;
}

.tab-text {
  font-size: 20rpx;
  color: #86909c;
  margin-top: 4rpx;
}

.tab-text--active {
  color: #2d63ff;
  font-weight: 500;
}

/* ========== 中间扫码按钮 ========== */
.tab-item--center {
  position: relative;
  justify-content: flex-end;
  padding-bottom: 16rpx;
}

.scan-btn {
  position: absolute;
  top: -22rpx;
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  background: #2d63ff;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6rpx 20rpx rgba(45, 99, 255, 0.3);
  transition: transform 0.15s ease;
}

.scan-btn--hover {
  transform: scale(0.92);
}

.scan-icon {
  width: 48rpx;
  height: 48rpx;
}

.tab-text--scan {
  margin-top: 26rpx;
}
</style>
