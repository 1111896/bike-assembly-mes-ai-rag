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
/* ========================================
   全局基础样式 — 自行车组装 MES
   ======================================== */

/* 页面基础 */
page {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC',
    'Hiragino Sans GB', 'Microsoft YaHei', 'Helvetica Neue', Helvetica, Arial,
    sans-serif;
  font-size: 28rpx;
  color: #1d2129;
  background: #f5f7fa;
  -webkit-font-smoothing: antialiased;
  line-height: 1.5;
}

/* 全局按钮重置（去除微信默认边框） */
button {
  padding: 0;
  margin: 0;
  line-height: inherit;
}

button::after {
  border: none;
}

/* 全局输入框重置 */
input,
textarea {
  font-family: inherit;
  font-size: inherit;
  color: inherit;
  box-sizing: border-box;
}

/* 全局图片 */
image {
  display: block;
}

/* 页面通用容器（供子页面复用） */
.page-container {
  min-height: 100vh;
  background: #f5f7fa;
  padding-bottom: constant(safe-area-inset-bottom);
  padding-bottom: env(safe-area-inset-bottom);
  box-sizing: border-box;
}

/* 通用卡片 */
.app-card {
  background: #ffffff;
  border-radius: 20rpx;
  border: 1rpx solid #eef0f5;
}

/* 通用空状态 */
.app-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 100rpx 40rpx;
}

.app-empty-icon {
  width: 100rpx;
  height: 100rpx;
  margin-bottom: 24rpx;
  opacity: 0.4;
}

.app-empty-title {
  font-size: 28rpx;
  font-weight: 500;
  color: #4e5969;
  margin-bottom: 10rpx;
}

.app-empty-desc {
  font-size: 24rpx;
  color: #86909c;
  text-align: center;
  line-height: 1.5;
}

/* 通用加载状态 */
.app-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 120rpx 40rpx;
}

.app-loading-text {
  font-size: 26rpx;
  color: #86909c;
  margin-top: 20rpx;
}

/* 通用底部安全区占位 */
.safe-bottom {
  padding-bottom: constant(safe-area-inset-bottom);
  padding-bottom: env(safe-area-inset-bottom);
}

/* ========================================
   通用组件样式（供全局复用）
   ======================================== */

/* 状态标签（统一样式） */
.status-tag {
  font-size: 22rpx;
  padding: 6rpx 14rpx;
  border-radius: 8rpx;
  font-weight: 500;
  display: inline-flex;
  align-items: center;
}

/* 筛选标签 */
.filter-tag {
  display: inline-flex;
  align-items: center;
  height: 56rpx;
  padding: 0 24rpx;
  font-size: 26rpx;
  border-radius: 28rpx;
  color: #4e5969;
  background: #f2f3f5;
  margin-right: 12rpx;
  flex-shrink: 0;
  transition: all 0.2s;
}

.filter-tag--active {
  color: #ffffff;
  background: #2d63ff;
}

/* 通用底部固定按钮栏 */
.bottom-fixed-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 20rpx 28rpx;
  padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
  background: #ffffff;
  box-shadow: 0 -2rpx 12rpx rgba(0, 0, 0, 0.04);
}

/* 模态框基础 */
.modal-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: flex-end;
  z-index: 100;
}

.modal-panel {
  width: 100%;
  background: #ffffff;
  border-radius: 28rpx 28rpx 0 0;
  max-height: 85vh;
  display: flex;
  flex-direction: column;
  padding-bottom: env(safe-area-inset-bottom);
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 32rpx;
  border-bottom: 1rpx solid #f2f3f5;
  flex-shrink: 0;
}

.modal-title {
  font-size: 32rpx;
  font-weight: 600;
  color: #1d2129;
}

.modal-close {
  font-size: 32rpx;
  color: #c9cdd4;
  padding: 8rpx;
  width: 48rpx;
  height: 48rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

.modal-body {
  padding: 28rpx 32rpx;
  flex: 1;
  overflow-y: auto;
}

.modal-footer {
  display: flex;
  gap: 16rpx;
  padding: 24rpx 32rpx;
  border-top: 1rpx solid #f2f3f5;
  flex-shrink: 0;
}

.modal-btn {
  flex: 1;
  height: 88rpx;
  line-height: 88rpx;
  font-size: 28rpx;
  font-weight: 500;
  border-radius: 16rpx;
  border: none;
  text-align: center;
}

.modal-btn--cancel {
  background: #f2f3f5;
  color: #4e5969;
}

.modal-btn--confirm {
  background: #2d63ff;
  color: #ffffff;
}

.modal-btn--confirm[disabled] {
  opacity: 0.5;
}

.modal-btn--danger {
  background: #f53f3f;
  color: #ffffff;
}

.modal-btn--danger[disabled] {
  opacity: 0.5;
}
</style>
