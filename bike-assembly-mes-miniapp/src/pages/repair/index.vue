<template>
  <view class="planned-page">
    <view class="planned-bg planned-bg--one" />
    <view class="planned-bg planned-bg--two" />
    <view class="planned-card">
      <view class="feature-tag"><view class="tag-dot" /><text>设备维护</text></view>
      <view class="icon-wrap"><image class="feature-icon" src="/static/icons/repair.svg" mode="aspectFit" /></view>
      <text class="planned-title">设备报修功能建设中</text>
      <text class="planned-desc">后续将支持故障报修、维修进度跟踪与处理结果记录。</text>
      <view class="planned-divider" />
      <text class="planned-tip">当前页面仅作功能规划展示，不影响其他生产作业。</text>
    </view>
  </view>
</template>

<script setup lang="ts">
// 功能规划页
</script>

<style scoped>
.planned-page { position: relative; display: flex; min-height: 100vh; align-items: center; justify-content: center; padding: 48rpx 32rpx 120rpx; overflow: hidden; background: #f3f6fb; }
.planned-bg { position: absolute; border-radius: 50%; background: #eaf1ff; filter: blur(2rpx); }
.planned-bg--one { width: 360rpx; height: 360rpx; top: -160rpx; right: -150rpx; }
.planned-bg--two { width: 240rpx; height: 240rpx; bottom: 30rpx; left: -130rpx; background: #edf7ff; }
.planned-card { position: relative; z-index: 2; display: flex; width: 100%; flex-direction: column; align-items: center; padding: 54rpx 38rpx 40rpx; border: 1rpx solid #e3eaf3; border-radius: 30rpx; background: rgba(255,255,255,.94); box-shadow: 0 18rpx 48rpx rgba(30,64,175,.09); }
.feature-tag { display: flex; align-items: center; padding: 7rpx 15rpx; border-radius: 999rpx; background: #eef4ff; color: #2563eb; font-size: 21rpx; font-weight: 600; }
.tag-dot { width: 8rpx; height: 8rpx; margin-right: 8rpx; border-radius: 50%; background: #2563eb; }
.icon-wrap { display: flex; width: 112rpx; height: 112rpx; align-items: center; justify-content: center; margin-top: 34rpx; border-radius: 30rpx; background: #eaf1ff; }
.feature-icon { width: 58rpx; height: 58rpx; }
.planned-title { margin-top: 28rpx; color: #172033; font-size: 34rpx; font-weight: 700; text-align: center; }
.planned-desc { margin-top: 14rpx; color: #6f7f94; font-size: 25rpx; line-height: 1.7; text-align: center; }
.planned-divider { width: 80rpx; height: 4rpx; margin-top: 30rpx; border-radius: 4rpx; background: #d8e4f7; }
.planned-tip { margin-top: 24rpx; color: #9aa6b7; font-size: 21rpx; line-height: 1.6; text-align: center; }
</style>
