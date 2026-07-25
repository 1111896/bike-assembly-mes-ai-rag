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
  z-index: 999;
  right: 24rpx;
  bottom: calc(16rpx + env(safe-area-inset-bottom, 0rpx));
  left: 24rpx;
  display: flex;
  align-items: center;
  justify-content: space-around;
  height: 104rpx;
  border: 1rpx solid rgba(220, 228, 239, .92);
  border-radius: 28rpx;
  background: rgba(255,255,255,.96);
  box-shadow: 0 16rpx 44rpx rgba(15, 39, 71, .14);
  backdrop-filter: blur(18rpx);
}
.tab-bar-bg { display: none; }
.tab-item {
  position: relative; z-index: 2; display: flex; flex: 1; height: 100%;
  flex-direction: column; align-items: center; justify-content: center;
}
.tab-item--hover { opacity: .72; }
.tab-icon { width: 42rpx; height: 42rpx; }
.tab-text { margin-top: 4rpx; color: #8492a6; font-size: 20rpx; }
.tab-text--active { color: #2563eb; font-weight: 700; }
.tab-item--center { position: relative; justify-content: flex-end; padding-bottom: 12rpx; }
.scan-btn {
  position: absolute; top: -34rpx; display: flex; align-items: center; justify-content: center;
  width: 104rpx; height: 104rpx; border: 8rpx solid #f3f6fb; border-radius: 50%;
  background: linear-gradient(145deg, #2f73f2, #1d4ed8); box-shadow: 0 12rpx 28rpx rgba(37,99,235,.3);
  transition: transform .15s ease;
}
.scan-btn::after { content: ''; position: absolute; inset: 12rpx; border: 1rpx solid rgba(255,255,255,.24); border-radius: 50%; }
.scan-btn--hover { transform: scale(.93); }
.scan-icon { position: relative; z-index: 2; width: 46rpx; height: 46rpx; }
.tab-text--scan { margin-top: 28rpx; color: #475569; font-weight: 600; }
</style>
