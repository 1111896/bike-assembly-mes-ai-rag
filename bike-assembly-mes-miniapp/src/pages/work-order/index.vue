<template>
  <view class="wo-page">
    <!-- 搜索栏 -->
    <view class="search-bar">
      <input
        class="search-input"
        v-model="searchText"
        placeholder="搜索工单编号或产品名称"
        placeholder-style="color: #b0b8c1"
        confirm-type="search"
        @confirm="onSearch"
      />
    </view>

    <!-- 数据范围筛选（仅全部数据权限可见） -->
    <view v-if="hasAllDataScope()" class="filter-bar scope-bar">
      <scroll-view scroll-x class="filter-scroll">
        <view
          v-for="s in scopeFilters"
          :key="s.value"
          class="filter-tag"
          :class="{ 'filter-tag--active': activeScope === s.value }"
          @click="activeScope = s.value"
        >
          {{ s.label }}
        </view>
      </scroll-view>
    </view>

    <!-- 状态筛选 -->
    <view class="filter-bar">
      <scroll-view scroll-x class="filter-scroll">
        <view
          v-for="f in statusFilters"
          :key="f.value"
          class="filter-tag"
          :class="{ 'filter-tag--active': activeFilter === f.value }"
          @click="onFilterChange(f.value)"
        >
          {{ f.label }}
        </view>
      </scroll-view>
    </view>

    <!-- 加载中 -->
    <view v-if="loading" class="state-box">
      <text class="state-text">加载中...</text>
    </view>

    <!-- 加载失败 -->
    <view v-else-if="loadError" class="state-box">
      <text class="state-text state-text--error">{{ loadError }}</text>
      <button class="state-retry-btn" @click="fetchData">重新加载</button>
    </view>

    <!-- 空数据 -->
    <view v-else-if="filteredList.length === 0" class="state-box">
      <text class="state-icon">📋</text>
      <text class="state-text">暂无工单数据</text>
    </view>

    <!-- 工单列表 -->
    <view v-else class="wo-list">
      <view
        v-for="order in filteredList"
        :key="order.workOrderId"
        class="wo-card"
        @click="goToDetail(order.workOrderId)"
      >
        <view class="wo-card-header">
          <text class="wo-no">{{ order.workOrderNo }}</text>
          <text class="wo-status" :class="'wo-status--' + getWorkOrderStatusClass(order.status)">
            {{ getWorkOrderStatusLabel(order.status) }}
          </text>
        </view>
        <view class="wo-card-body">
          <view class="wo-info-row">
            <text class="wo-info-label">产品</text>
            <text class="wo-info-value wo-info-value--ellipsis">{{ getItemName(order.itemId) }}</text>
          </view>
          <view class="wo-info-row">
            <text class="wo-info-label">计划数量</text>
            <text class="wo-info-value">{{ order.planQty }} {{ order.unit }}</text>
          </view>
          <view class="wo-info-row">
            <text class="wo-info-label">计划时间</text>
            <text class="wo-info-value">
              {{ formatDateRange(order.planStartTime, order.planEndTime) }}
            </text>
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
import { hasPermission, hasAllDataScope } from '@/utils/permission'
import { getWorkOrderListApi } from '@/api/workOrder'
import { getBaseItemListApi } from '@/api/reference'
import { getWorkOrderStatusLabel, getWorkOrderStatusClass } from '@/types/workOrder'
import type { WorkOrderVO } from '@/types/workOrder'
import type { BaseItemVO } from '@/types/reference'

const userStore = useUserStore()

const loading = ref(false)
const loadError = ref('')
const searchText = ref('')
const activeFilter = ref('')
const activeScope = ref('mine')

/** 数据范围筛选选项 */
const scopeFilters = [
  { label: '我的工单', value: 'mine' },
  { label: '全部工单', value: 'all' },
]

/** 全部工单数据 */
const orderList = ref<WorkOrderVO[]>([])
/** itemId → itemName 映射 */
const itemMap = ref<Record<number, string>>({})

/** 状态筛选选项 */
const statusFilters = [
  { label: '全部', value: '' },
  { label: '待生产', value: '0' },
  { label: '生产中', value: '1' },
  { label: '已完成', value: '2' },
  { label: '已关闭', value: '3' },
]

/** 筛选 + 搜索后的列表 */
const filteredList = computed(() => {
  let list = orderList.value
  // 状态筛选
  if (activeFilter.value !== '') {
    list = list.filter((o) => o.status === activeFilter.value)
  }
  // 搜索：工单编号或产品名称
  const keyword = searchText.value.trim().toLowerCase()
  if (keyword) {
    list = list.filter((o) => {
      const itemName = getItemName(o.itemId).toLowerCase()
      return o.workOrderNo.toLowerCase().includes(keyword) || itemName.includes(keyword)
    })
  }
  return list
})

onShow(() => {
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  if (!hasPermission('app:work-order:view')) {
    uni.showToast({ title: '暂无访问权限', icon: 'none' })
    uni.navigateBack()
    return
  }
  fetchData()
})

onPullDownRefresh(() => {
  fetchData().finally(() => {
    uni.stopPullDownRefresh()
  })
})

/** 拉取工单列表和物料参考数据 */
async function fetchData(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    // 并行拉取工单和物料数据
    const [orders, items] = await Promise.all([getWorkOrderListApi(), getBaseItemListApi()])
    // 按创建时间降序排列（最新在前）
    orders.sort((a, b) => {
      if (a.createTime && b.createTime) {
        return b.createTime.localeCompare(a.createTime)
      }
      return 0
    })
    orderList.value = orders
    // 构建 itemId → itemName 映射
    const map: Record<number, string> = {}
    items.forEach((item: BaseItemVO) => {
      map[item.itemId] = item.itemName
    })
    itemMap.value = map
  } catch {
    loadError.value = '数据加载失败，请检查网络后重试'
  } finally {
    loading.value = false
  }
}

/** 根据 itemId 获取物料名称 */
function getItemName(itemId: number): string {
  return itemMap.value[itemId] || `物料#${itemId}`
}

/** 格式化计划时间范围 */
function formatDateRange(start: string | null, end: string | null): string {
  const fmt = (s: string | null): string => {
    if (!s) return '—'
    // 后端返回 ISO 格式，截取日期部分
    return s.substring(0, 10)
  }
  return `${fmt(start)} ~ ${fmt(end)}`
}

/** 切换筛选条件 */
function onFilterChange(value: string): void {
  activeFilter.value = value
}

/** 搜索确认 */
function onSearch(): void {
  // 由 computed 自动响应 searchText 变化
}

/** 跳转工单详情 */
function goToDetail(workOrderId: number): void {
  uni.navigateTo({ url: `/pages/work-order/detail?id=${workOrderId}` })
}
</script>

<style scoped>
.wo-page {
  min-height: 100vh;
  background: #f0f2f5;
  padding-bottom: env(safe-area-inset-bottom);
}

/* 搜索栏 */
.search-bar {
  padding: 20rpx 24rpx;
  background: #ffffff;
}

.search-input {
  height: 72rpx;
  background: #f7f8fa;
  border-radius: 36rpx;
  padding: 0 32rpx;
  font-size: 28rpx;
  color: #1a2332;
}

/* 筛选栏 */
.filter-bar {
  background: #ffffff;
  padding: 0 24rpx 20rpx;
}

.filter-scroll {
  display: flex;
  white-space: nowrap;
}

.filter-tag {
  display: inline-flex;
  align-items: center;
  height: 56rpx;
  padding: 0 28rpx;
  font-size: 26rpx;
  color: #3c4a5c;
  background: #f0f2f5;
  border-radius: 28rpx;
  margin-right: 16rpx;
  flex-shrink: 0;
}

.filter-tag--active {
  color: #ffffff;
  background: #2d63ff;
}

/* 通用状态 */
.state-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 120rpx 40rpx;
}

.state-icon {
  font-size: 80rpx;
  margin-bottom: 24rpx;
}

.state-text {
  font-size: 28rpx;
  color: #8492a6;
}

.state-text--error {
  color: #e74c3c;
  margin-bottom: 24rpx;
}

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

/* 工单列表 */
.wo-list {
  padding: 20rpx 24rpx;
}

.wo-card {
  background: #ffffff;
  border-radius: 12rpx;
  padding: 28rpx;
  margin-bottom: 20rpx;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}

.wo-card:active {
  background: #f7f8fa;
}

.wo-card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20rpx;
}

.wo-no {
  font-size: 30rpx;
  font-weight: 600;
  color: #1a2332;
}

.wo-status {
  font-size: 24rpx;
  padding: 6rpx 16rpx;
  border-radius: 8rpx;
  font-weight: 500;
}

.wo-status--pending {
  color: #f39c12;
  background: #fef9e7;
}

.wo-status--in-progress {
  color: #2d63ff;
  background: #eaf0ff;
}

.wo-status--completed {
  color: #27ae60;
  background: #eafaf1;
}

.wo-status--closed {
  color: #8492a6;
  background: #f0f2f5;
}

.wo-status--default {
  color: #3c4a5c;
  background: #f0f2f5;
}

.wo-card-body {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}

.wo-info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.wo-info-label {
  font-size: 26rpx;
  color: #8492a6;
  flex-shrink: 0;
}

.wo-info-value {
  font-size: 26rpx;
  color: #3c4a5c;
  text-align: right;
  max-width: 400rpx;
}

.wo-info-value--ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
