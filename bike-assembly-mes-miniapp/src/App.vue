<script setup lang="ts">
import { onLaunch, onShow, onHide } from '@dcloudio/uni-app'

onLaunch(() => {
  console.log('App Launch')
})

onShow(() => {
  console.log('App Show')
})

onHide(() => {
  console.log('App Hide')
})
</script>

<style>
/* 自行车装配 MES 移动作业端：全局视觉基线 */
page {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC',
    'Hiragino Sans GB', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif;
  font-size: 28rpx;
  line-height: 1.5;
  color: #172033;
  background: #f3f6fb;
  -webkit-font-smoothing: antialiased;
}

view,
text,
button,
input,
textarea,
image,
scroll-view {
  box-sizing: border-box;
}

button {
  padding: 0;
  margin: 0;
  line-height: inherit;
}

button::after { border: none; }

input,
textarea {
  font-family: inherit;
  font-size: inherit;
  color: inherit;
}

image { display: block; }

.page-container {
  min-height: 100vh;
  background: #f3f6fb;
  padding-bottom: constant(safe-area-inset-bottom);
  padding-bottom: env(safe-area-inset-bottom);
}

.app-card {
  background: #ffffff;
  border: 1rpx solid #e5ebf3;
  border-radius: 24rpx;
  box-shadow: 0 8rpx 28rpx rgba(30, 64, 175, 0.055);
}

.app-empty,
.app-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 112rpx 40rpx;
}

.app-empty-icon {
  width: 108rpx;
  height: 108rpx;
  margin-bottom: 26rpx;
  opacity: 0.42;
}

.app-empty-title {
  margin-bottom: 10rpx;
  font-size: 30rpx;
  font-weight: 600;
  color: #334155;
}

.app-empty-desc,
.app-loading-text {
  font-size: 24rpx;
  line-height: 1.65;
  color: #7b8aa0;
  text-align: center;
}

.app-loading-text { margin-top: 20rpx; }

.safe-bottom {
  padding-bottom: constant(safe-area-inset-bottom);
  padding-bottom: env(safe-area-inset-bottom);
}

.status-tag {
  display: inline-flex;
  align-items: center;
  min-height: 40rpx;
  padding: 4rpx 14rpx;
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 600;
}

.filter-tag {
  display: inline-flex;
  align-items: center;
  height: 58rpx;
  padding: 0 24rpx;
  margin-right: 12rpx;
  flex-shrink: 0;
  border: 1rpx solid #e3e9f1;
  border-radius: 999rpx;
  background: #ffffff;
  color: #64748b;
  font-size: 25rpx;
  transition: all 0.2s ease;
}

.filter-tag--active {
  border-color: #2563eb;
  background: #2563eb;
  color: #ffffff;
  box-shadow: 0 6rpx 16rpx rgba(37, 99, 235, 0.18);
}

.bottom-fixed-bar {
  position: fixed;
  right: 0;
  bottom: 0;
  left: 0;
  padding: 18rpx 28rpx;
  padding-bottom: calc(18rpx + env(safe-area-inset-bottom));
  border-top: 1rpx solid #e7edf5;
  background: rgba(255, 255, 255, 0.97);
  box-shadow: 0 -10rpx 32rpx rgba(15, 23, 42, 0.06);
  backdrop-filter: blur(16rpx);
}

.modal-mask {
  position: fixed;
  z-index: 100;
  inset: 0;
  display: flex;
  align-items: flex-end;
  background: rgba(15, 23, 42, 0.48);
  backdrop-filter: blur(4rpx);
}

.modal-panel {
  display: flex;
  flex-direction: column;
  width: 100%;
  max-height: 88vh;
  padding-bottom: env(safe-area-inset-bottom);
  overflow: hidden;
  border-radius: 32rpx 32rpx 0 0;
  background: #ffffff;
  box-shadow: 0 -18rpx 48rpx rgba(15, 23, 42, 0.16);
}

.modal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 32rpx;
  border-bottom: 1rpx solid #edf1f6;
  flex-shrink: 0;
}

.modal-title {
  font-size: 32rpx;
  font-weight: 700;
  color: #172033;
}

.modal-close {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 54rpx;
  height: 54rpx;
  border-radius: 50%;
  background: #f3f6fa;
  color: #8492a6;
  font-size: 28rpx;
}

.modal-body {
  flex: 1;
  padding: 30rpx 32rpx;
  overflow-y: auto;
}

.modal-footer {
  display: flex;
  gap: 16rpx;
  padding: 22rpx 32rpx 26rpx;
  border-top: 1rpx solid #edf1f6;
  flex-shrink: 0;
}

.modal-btn {
  flex: 1;
  height: 88rpx;
  border: none;
  border-radius: 18rpx;
  font-size: 28rpx;
  font-weight: 600;
  line-height: 88rpx;
  text-align: center;
}

.modal-btn--cancel { background: #f1f5f9; color: #475569; }
.modal-btn--confirm { background: #2563eb; color: #ffffff; box-shadow: 0 8rpx 20rpx rgba(37, 99, 235, 0.2); }
.modal-btn--danger { background: #ef4444; color: #ffffff; }
.modal-btn--confirm[disabled],
.modal-btn--danger[disabled] { opacity: 0.5; }
</style>
