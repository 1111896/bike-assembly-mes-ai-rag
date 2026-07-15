<template>
  <view class="inv-page">
    <!-- 搜索栏 -->
    <view class="search-bar">
      <view class="search-input-wrap">
        <text class="search-icon">🔍</text>
        <input
          class="search-input"
          v-model="searchKeyword"
          placeholder="输入物料名称或编码搜索"
          placeholder-style="color: #b0b8c1"
          @confirm="onSearch"
        />
        <text v-if="searchKeyword" class="search-clear" @click="clearSearch">✕</text>
      </view>
    </view>

    <!-- 摘要 -->
    <view class="summary-bar">
      <view class="summary-item">
        <text class="summary-num">{{ summary.total }}</text>
        <text class="summary-label">库存条目</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--ok">{{ summary.ok }}</text>
        <text class="summary-label">充足</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--low">{{ summary.low }}</text>
        <text class="summary-label">低库存</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--out">{{ summary.out }}</text>
        <text class="summary-label">缺货</text>
      </view>
    </view>

    <!-- 加载中 -->
    <view v-if="loading" class="state-box"><text class="state-text">加载中...</text></view>

    <!-- 加载失败 -->
    <view v-else-if="loadError" class="state-box">
      <text class="state-text state-text--error">{{ loadError }}</text>
      <button class="state-retry-btn" @click="fetchData">重新加载</button>
    </view>

    <!-- 空数据 -->
    <view v-else-if="filteredList.length === 0" class="state-box">
      <text class="state-icon">📦</text>
      <text class="state-text">{{ searchKeyword ? '未找到匹配物料' : '暂无库存数据' }}</text>
    </view>

    <!-- 库存列表 -->
    <view v-else class="inventory-list">
      <view
        v-for="inv in filteredList"
        :key="inv.inventoryId"
        class="inventory-card"
      >
        <view class="card-header">
          <view class="header-left">
            <text class="item-name">{{ inv.itemName }}</text>
            <text class="item-code">{{ inv.itemCode }}</text>
          </view>
          <view class="header-right">
            <text class="stock-badge" :class="getStockStatus(inv.qty).class">
              {{ getStockStatus(inv.qty).label }}
            </text>
          </view>
        </view>

        <view class="card-body">
          <view class="qty-row">
            <view class="qty-item">
              <text class="qty-label">库存数量</text>
              <text class="qty-value">{{ formatQty(inv.qty) }} {{ inv.unit }}</text>
            </view>
            <view class="qty-item">
              <text class="qty-label">锁定数量</text>
              <text class="qty-value qty-value--locked">{{ formatQty(inv.lockedQty) }} {{ inv.unit }}</text>
            </view>
            <view class="qty-item">
              <text class="qty-label">可用数量</text>
              <text
                class="qty-value qty-value--available"
                :class="inv.qty - inv.lockedQty <= 0 ? 'text--danger' : 'text--success'"
              >
                {{ formatQty(inv.qty - inv.lockedQty) }} {{ inv.unit }}
              </text>
            </view>
          </view>

          <view class="info-row">
            <view class="info-item">
              <text class="info-label">库位</text>
              <text class="info-value">{{ inv.locationName || inv.locationCode || '—' }}</text>
            </view>
            <view class="info-item">
              <text class="info-label">批次号</text>
              <text class="info-value">{{ inv.batchNo || '—' }}</text>
            </view>
            <view class="info-item">
              <text class="info-label">更新时间</text>
              <text class="info-value">{{ formatTime(inv.updateTime) }}</text>
            </view>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { hasPermission } from '@/utils/permission'
import { getInventoryListApi } from '@/api/inventory'
import { getStockStatus } from '@/types/inventory'
import type { WmsInventoryVO } from '@/types/inventory'

const userStore = useUserStore()

// ==================== 数据状态 ====================

const loading = ref(false)
const loadError = ref('')
const inventoryList = ref<WmsInventoryVO[]>([])
const searchKeyword = ref('')

// ==================== 计算属性 ====================

const summary = computed(() => {
  const total = inventoryList.value.length
  const ok = inventoryList.value.filter((i) => i.qty >= 10).length
  const low = inventoryList.value.filter((i) => i.qty > 0 && i.qty < 10).length
  const out = inventoryList.value.filter((i) => i.qty <= 0).length
  return { total, ok, low, out }
})

const filteredList = computed(() => {
  if (!searchKeyword.value.trim()) return inventoryList.value
  const kw = searchKeyword.value.trim().toLowerCase()
  return inventoryList.value.filter(
    (i) =>
      i.itemName?.toLowerCase().includes(kw) ||
      i.itemCode?.toLowerCase().includes(kw),
  )
})

// ==================== 生命周期 ====================

onShow(() => {
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  if (!hasPermission('app:inventory:view')) {
    uni.showToast({ title: '暂无访问权限', icon: 'none' })
    uni.navigateBack()
    return
  }
  fetchData()
})

onPullDownRefresh(() => {
  fetchData().finally(() => uni.stopPullDownRefresh())
})

// ==================== 数据加载 ====================

async function fetchData(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const list = await getInventoryListApi()
    inventoryList.value = list
  } catch {
    loadError.value = '数据加载失败，请检查网络后重试'
  } finally {
    loading.value = false
  }
}

// ==================== 搜索 ====================

function onSearch(): void {
  // 前端本地筛选，无需重新请求
}

function clearSearch(): void {
  searchKeyword.value = ''
}

// ==================== 格式化 ====================

function formatQty(qty: number): string {
  return Number(qty.toFixed(2)).toString()
}

function formatTime(s: string | null): string {
  if (!s) return '—'
  return s.substring(0, 16).replace('T', ' ')
}
</script>

<style scoped>
.inv-page {
  min-height: 100vh;
  background: #f0f2f5;
}

/* ===== 搜索栏 ===== */
.search-bar {
  background: #ffffff;
  padding: 20rpx 24rpx;
  margin-bottom: 4rpx;
}

.search-input-wrap {
  display: flex;
  align-items: center;
  background: #f0f2f5;
  border-radius: 36rpx;
  padding: 0 24rpx;
  height: 72rpx;
}

.search-icon {
  font-size: 32rpx;
  margin-right: 12rpx;
}

.search-input {
  flex: 1;
  font-size: 28rpx;
  color: #1a2332;
}

.search-clear {
  font-size: 32rpx;
  color: #b0b8c1;
  padding: 8rpx;
}

/* ===== 摘要栏 ===== */
.summary-bar {
  display: flex;
  background: #ffffff;
  padding: 24rpx 20rpx;
  justify-content: space-around;
  margin-bottom: 4rpx;
}

.summary-item {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.summary-num {
  font-size: 40rpx;
  font-weight: 700;
  color: #1a2332;
}

.summary-num--ok { color: #27ae60; }
.summary-num--low { color: #f39c12; }
.summary-num--out { color: #e74c3c; }

.summary-label {
  font-size: 22rpx;
  color: #8492a6;
  margin-top: 2rpx;
}

/* ===== 通用状态 ===== */
.state-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 120rpx 40rpx;
}

.state-icon { font-size: 80rpx; margin-bottom: 24rpx; }

.state-text { font-size: 28rpx; color: #8492a6; }

.state-text--error { color: #e74c3c; margin-bottom: 24rpx; }

.state-retry-btn {
  width: 200rpx;
  height: 64rpx;
  line-height: 64rpx;
  font-size: 26rpx;
  color: #2d63ff;
  background: #ffffff;
  border: 2rpx solid #2d63ff;
  border-radius: 32rpx;
}

/* ===== 库存列表 ===== */
.inventory-list {
  padding: 20rpx 24rpx 40rpx;
}

.inventory-card {
  background: #ffffff;
  border-radius: 12rpx;
  padding: 28rpx;
  margin-bottom: 20rpx;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 20rpx;
}

.header-left {
  display: flex;
  flex-direction: column;
  flex: 1;
}

.item-name {
  font-size: 30rpx;
  font-weight: 600;
  color: #1a2332;
}

.item-code {
  font-size: 24rpx;
  color: #8492a6;
  margin-top: 6rpx;
}

.stock-badge {
  font-size: 24rpx;
  padding: 6rpx 16rpx;
  border-radius: 8rpx;
  font-weight: 500;
}

.stock--ok { color: #27ae60; background: #eafaf1; }
.stock--low { color: #f39c12; background: #fef9e7; }
.stock--out { color: #e74c3c; background: #fdedec; }

/* ===== 数量行 ===== */
.qty-row {
  display: flex;
  background: #f7f8fa;
  border-radius: 10rpx;
  padding: 20rpx;
  margin-bottom: 16rpx;
}

.qty-item {
  flex: 1;
  text-align: center;
}

.qty-label {
  display: block;
  font-size: 22rpx;
  color: #8492a6;
  margin-bottom: 8rpx;
}

.qty-value {
  font-size: 28rpx;
  font-weight: 600;
  color: #1a2332;
}

.qty-value--locked { color: #f39c12; }
.qty-value--available { font-size: 30rpx; }

.text--success { color: #27ae60; }
.text--danger { color: #e74c3c; }

/* ===== 信息行 ===== */
.info-row {
  display: flex;
  flex-wrap: wrap;
}

.info-item {
  flex: 1 1 50%;
  margin-bottom: 10rpx;
}

.info-label {
  display: block;
  font-size: 22rpx;
  color: #8492a6;
  margin-bottom: 4rpx;
}

.info-value {
  font-size: 24rpx;
  color: #3c4a5c;
}
</style>
