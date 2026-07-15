<template>
  <view class="qc-page">
    <!-- 顶部摘要 -->
    <view class="summary-bar">
      <view class="summary-item">
        <text class="summary-num">{{ summary.total }}</text>
        <text class="summary-label">全部质检</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--pass">{{ summary.pass }}</text>
        <text class="summary-label">合格</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--fail">{{ summary.fail }}</text>
        <text class="summary-label">不合格</text>
      </view>
    </view>

    <!-- 筛选栏 -->
    <view class="filter-bar">
      <picker
        class="filter-picker"
        mode="selector"
        :range="workOrderOptions"
        range-key="label"
        @change="onWorkOrderFilter"
      >
        <view class="filter-tag" :class="{ 'filter-tag--active': filterWorkOrderId }">
          {{ filterWorkOrderId ? selectedWorkOrderLabel : '全部工单 ▾' }}
        </view>
      </picker>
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
      <text class="state-icon">🔍</text>
      <text class="state-text">暂无质检记录</text>
      <text class="state-sub">点击下方按钮新建质检</text>
    </view>

    <!-- 质检列表 -->
    <view v-else class="inspection-list">
      <view
        v-for="insp in filteredList"
        :key="insp.inspectionId"
        class="inspection-card"
        @click="toggleExpand(insp.inspectionId)"
      >
        <!-- 头部：质检单号 + 结果 -->
        <view class="card-header">
          <view class="header-left">
            <text class="inspection-no">{{ insp.inspectionNo }}</text>
            <text class="wo-no">{{ getWorkOrderNo(insp.workOrderId) }}</text>
          </view>
          <view class="header-right">
            <text class="result-tag" :class="getInspectionResultClass(insp.result)">
              {{ getInspectionResultLabel(insp.result) }}
            </text>
            <text class="expand-icon">{{ expandedIds.has(insp.inspectionId) ? '▴' : '▾' }}</text>
          </view>
        </view>

        <!-- 基本信息 -->
        <view class="card-body">
          <view class="info-row">
            <text class="info-label">工序</text>
            <text class="info-value">{{ getProcessName(insp.processId) }}</text>
          </view>
          <view class="info-row">
            <text class="info-label">检验人</text>
            <text class="info-value">{{ insp.inspector || '—' }}</text>
          </view>
          <view class="info-row">
            <text class="info-label">检验时间</text>
            <text class="info-value">{{ formatTime(insp.inspectionTime) }}</text>
          </view>
        </view>

        <!-- 展开质检明细 -->
        <view v-if="expandedIds.has(insp.inspectionId)" class="card-detail">
          <view class="detail-title">质检明细</view>
          <view
            v-for="(item, idx) in parseDetails(insp.detailsJson)"
            :key="idx"
            class="detail-item"
          >
            <view class="detail-item-header">
              <text class="detail-item-name">{{ item.itemName }}</text>
              <text class="detail-item-result" :class="getInspectionResultClass(item.result)">
                {{ getInspectionResultLabel(item.result) }}
              </text>
            </view>
            <text class="detail-item-standard">标准：{{ item.standard }}</text>
            <text class="detail-item-actual">实测：{{ item.actual || '—' }}</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部新建按钮 -->
    <view v-if="hasPermission('app:inspection:create')" class="bottom-bar">
      <button class="create-btn" @click="openCreateForm">+ 新建质检单</button>
    </view>

    <!-- ========== 新建质检弹窗 ========== -->
    <view v-if="showCreateForm" class="modal-mask" @click="showCreateForm = false">
      <view class="modal-panel" @click.stop>
        <view class="modal-header">
          <text class="modal-title">新建质检单</text>
          <text class="modal-close" @click="showCreateForm = false">✕</text>
        </view>
        <scroll-view scroll-y class="modal-body">
          <!-- 选择工单 -->
          <view class="form-item">
            <text class="form-label">工单 <text class="form-required">*</text></text>
            <picker
              mode="selector"
              :range="workOrderOptions"
              range-key="label"
              @change="(e: any) => onSelectWorkOrder(e.detail.value)"
            >
              <view class="form-picker">
                {{ createForm.workOrderId ? getWorkOrderNo(createForm.workOrderId) : '请选择工单' }}
              </view>
            </picker>
          </view>

          <!-- 选择工序 -->
          <view class="form-item">
            <text class="form-label">工序 <text class="form-required">*</text></text>
            <picker
              mode="selector"
              :range="processOptions"
              range-key="label"
              @change="(e: any) => onSelectProcess(e.detail.value)"
            >
              <view class="form-picker">
                {{ createForm.processId ? getProcessName(createForm.processId) : '请选择工序' }}
              </view>
            </picker>
          </view>

          <!-- 质检项（选择工序后加载） -->
          <view v-if="createForm.processId && inspectionItems.length > 0" class="inspection-items-section">
            <text class="section-title">检验项目</text>
            <view
              v-for="(item, idx) in inspectionItems"
              :key="item.inspectionItemId"
              class="qc-item-block"
            >
              <view class="qc-item-header">
                <text class="qc-item-name">{{ item.itemName }}</text>
                <view class="qc-item-result-toggle">
                  <view
                    class="result-opt result-opt--pass"
                    :class="{ 'result-opt--active': itemResults[idx] === 'P' }"
                    @click="itemResults[idx] = 'P'"
                  >
                    合格
                  </view>
                  <view
                    class="result-opt result-opt--fail"
                    :class="{ 'result-opt--active': itemResults[idx] === 'F' }"
                    @click="itemResults[idx] = 'F'"
                  >
                    不合格
                  </view>
                </view>
              </view>
              <text class="qc-item-standard">标准：{{ item.standard || '—' }}</text>
              <input
                class="form-input form-input--small"
                v-model="itemActuals[idx]"
                placeholder="请输入实测情况"
                placeholder-style="color: #b0b8c1"
              />
            </view>

            <!-- 整体结果摘要 -->
            <view class="overall-result">
              <text class="overall-label">综合判定：</text>
              <text class="result-tag result-tag--lg" :class="getInspectionResultClass(overallResult)">
                {{ getInspectionResultLabel(overallResult) }}
              </text>
            </view>
          </view>

          <!-- 未加载到质检项 -->
          <view v-if="createForm.processId && inspectionItemsLoaded && inspectionItems.length === 0" class="empty-items">
            <text class="empty-items-text">该工序暂无质检项标准</text>
          </view>
        </scroll-view>
        <view class="modal-footer">
          <button class="modal-btn modal-btn--cancel" @click="showCreateForm = false">取消</button>
          <button class="modal-btn modal-btn--confirm" :disabled="submitting || !canSubmit" @click="submitCreate">
            {{ submitting ? '提交中...' : '确认提交' }}
          </button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { hasPermission } from '@/utils/permission'
import { getInspectionListApi, getInspectionItemListApi, createInspectionApi } from '@/api/inspection'
import { getWorkOrderListApi } from '@/api/workOrder'
import { getBaseProcessListApi } from '@/api/reference'
import {
  getInspectionResultLabel,
  getInspectionResultClass,
} from '@/types/inspection'
import type {
  QmsInspectionVO,
  QmsInspectionItemVO,
  InspectionDetailItem,
} from '@/types/inspection'
import type { WorkOrderVO } from '@/types/workOrder'
import type { BaseProcessVO } from '@/types/reference'

const userStore = useUserStore()

// ==================== 数据状态 ====================

const loading = ref(false)
const loadError = ref('')
const submitting = ref(false)

const inspectionList = ref<QmsInspectionVO[]>([])
const workOrderList = ref<WorkOrderVO[]>([])
const processRefs = ref<BaseProcessVO[]>([])
const inspectionItems = ref<QmsInspectionItemVO[]>([])
const inspectionItemsLoaded = ref(false)

const filterWorkOrderId = ref<number>(0)
const expandedIds = ref(new Set<number>())

// ==================== 弹窗状态 ====================

const showCreateForm = ref(false)

const createForm = reactive({
  workOrderId: 0,
  processId: 0,
})

const itemResults = ref<string[]>([])
const itemActuals = ref<string[]>([])

// ==================== 计算属性 ====================

const summary = computed(() => {
  const total = inspectionList.value.length
  const pass = inspectionList.value.filter((i) => i.result === 'P').length
  const fail = inspectionList.value.filter((i) => i.result === 'F').length
  return { total, pass, fail }
})

const filteredList = computed(() => {
  let list = inspectionList.value
  if (filterWorkOrderId.value) {
    list = list.filter((i) => i.workOrderId === filterWorkOrderId.value)
  }
  return [...list].sort((a, b) => {
    if (a.inspectionTime && b.inspectionTime) {
      return b.inspectionTime.localeCompare(a.inspectionTime)
    }
    return 0
  })
})

const workOrderOptions = computed(() =>
  workOrderList.value.map((wo) => ({
    label: `${wo.workOrderNo}`,
    value: wo.workOrderId,
  })),
)

const selectedWorkOrderLabel = computed(() => {
  const wo = workOrderList.value.find((w) => w.workOrderId === filterWorkOrderId.value)
  return wo ? wo.workOrderNo : ''
})

const processOptions = computed(() =>
  processRefs.value.map((p) => ({ label: p.processName, value: p.processId })),
)

/** 综合判定：全部 P → P，任一 F → F */
const overallResult = computed(() => {
  if (itemResults.value.length === 0) return '0'
  if (itemResults.value.some((r) => r === 'F')) return 'F'
  if (itemResults.value.every((r) => r === 'P')) return 'P'
  return '0'
})

/** 是否可提交 */
const canSubmit = computed(() => {
  if (!createForm.workOrderId || !createForm.processId) return false
  if (inspectionItems.value.length === 0) return false
  // 所有质检项都必须选择结果
  if (itemResults.value.length !== inspectionItems.value.length) return false
  if (itemResults.value.some((r) => !r)) return false
  return true
})

// ==================== 生命周期 ====================

onShow(() => {
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  if (!hasPermission('app:inspection:view')) {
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
    const [inspections, orders, processes] = await Promise.all([
      getInspectionListApi(),
      getWorkOrderListApi(),
      getBaseProcessListApi(),
    ])
    inspectionList.value = inspections
    workOrderList.value = orders
    processRefs.value = processes
  } catch {
    loadError.value = '数据加载失败，请检查网络后重试'
  } finally {
    loading.value = false
  }
}

// ==================== 名称解析 ====================

function getWorkOrderNo(workOrderId: number): string {
  const wo = workOrderList.value.find((w) => w.workOrderId === workOrderId)
  return wo ? wo.workOrderNo : `工单#${workOrderId}`
}

function getProcessName(processId: number | null): string {
  if (!processId) return '—'
  const p = processRefs.value.find((p) => p.processId === processId)
  return p ? p.processName : `工序#${processId}`
}

function formatTime(s: string | null): string {
  if (!s) return '—'
  return s.substring(0, 16).replace('T', ' ')
}

/** 解析 detailsJson 为质检明细数组 */
function parseDetails(json: string): InspectionDetailItem[] {
  if (!json) return []
  try {
    const parsed = JSON.parse(json)
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

// ==================== 展开/收起 ====================

function toggleExpand(inspectionId: number): void {
  const next = new Set(expandedIds.value)
  if (next.has(inspectionId)) {
    next.delete(inspectionId)
  } else {
    next.add(inspectionId)
  }
  expandedIds.value = next
}

// ==================== 筛选 ====================

function onWorkOrderFilter(e: { detail: { value: number } }): void {
  const idx = e.detail.value
  filterWorkOrderId.value = idx >= 0 ? workOrderOptions.value[idx]?.value ?? 0 : 0
}

// ==================== 弹窗：新建质检 ====================

function openCreateForm(): void {
  createForm.workOrderId = 0
  createForm.processId = 0
  inspectionItems.value = []
  inspectionItemsLoaded.value = false
  itemResults.value = []
  itemActuals.value = []
  showCreateForm.value = true
}

function onSelectWorkOrder(idx: number): void {
  createForm.workOrderId = workOrderOptions.value[idx]?.value ?? 0
  // 切换工单时重置工序和质检项
  createForm.processId = 0
  inspectionItems.value = []
  inspectionItemsLoaded.value = false
  itemResults.value = []
  itemActuals.value = []
}

async function onSelectProcess(idx: number): Promise<void> {
  const processId = processOptions.value[idx]?.value ?? 0
  createForm.processId = processId
  itemResults.value = []
  itemActuals.value = []

  if (!processId) {
    inspectionItems.value = []
    inspectionItemsLoaded.value = false
    return
  }

  // 加载该工序的质检项
  uni.showLoading({ title: '加载质检项...', mask: true })
  try {
    const items = await getInspectionItemListApi(processId)
    inspectionItems.value = items
    itemResults.value = items.map(() => '')
    itemActuals.value = items.map(() => '')
    inspectionItemsLoaded.value = true
    if (items.length === 0) {
      uni.showToast({ title: '该工序暂无质检项', icon: 'none' })
    }
  } catch {
    uni.showToast({ title: '加载质检项失败', icon: 'none' })
    inspectionItems.value = []
    inspectionItemsLoaded.value = true
  } finally {
    uni.hideLoading()
  }
}

async function submitCreate(): Promise<void> {
  if (!canSubmit.value) return

  // 构建 detailsJson
  const details: InspectionDetailItem[] = inspectionItems.value.map((item, idx) => ({
    itemName: item.itemName,
    standard: item.standard || '',
    result: itemResults.value[idx] as 'P' | 'F',
    actual: itemActuals.value[idx] || '',
  }))

  submitting.value = true
  try {
    await createInspectionApi({
      workOrderId: createForm.workOrderId,
      processId: createForm.processId,
      result: overallResult.value,
      detailsJson: JSON.stringify(details),
    })
    uni.showToast({ title: '质检单创建成功', icon: 'success' })
    showCreateForm.value = false
    await fetchData()
  } catch {
    // 错误已由 request 层展示
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.qc-page {
  min-height: 100vh;
  background: #f0f2f5;
  padding-bottom: 120rpx;
}

/* ===== 摘要栏 ===== */
.summary-bar {
  display: flex;
  background: #ffffff;
  padding: 28rpx 32rpx;
  justify-content: space-around;
  margin-bottom: 4rpx;
}

.summary-item {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.summary-num {
  font-size: 44rpx;
  font-weight: 700;
  color: #1a2332;
}

.summary-num--pass { color: #27ae60; }
.summary-num--fail { color: #e74c3c; }

.summary-label {
  font-size: 24rpx;
  color: #8492a6;
  margin-top: 4rpx;
}

/* ===== 筛选栏 ===== */
.filter-bar {
  background: #ffffff;
  padding: 16rpx 24rpx 20rpx;
  display: flex;
  align-items: center;
  margin-bottom: 4rpx;
}

.filter-picker {
  flex-shrink: 0;
}

.filter-tag {
  display: inline-flex;
  align-items: center;
  height: 56rpx;
  padding: 0 24rpx;
  font-size: 26rpx;
  color: #3c4a5c;
  background: #f0f2f5;
  border-radius: 28rpx;
}

.filter-tag--active {
  color: #ffffff;
  background: #2d63ff;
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

.state-text {
  font-size: 28rpx;
  color: #8492a6;
}

.state-text--error {
  color: #e74c3c;
  margin-bottom: 24rpx;
}

.state-sub {
  font-size: 24rpx;
  color: #b0b8c1;
  margin-top: 12rpx;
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

/* ===== 质检列表 ===== */
.inspection-list {
  padding: 20rpx 24rpx;
}

.inspection-card {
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
  margin-bottom: 16rpx;
}

.header-left {
  display: flex;
  flex-direction: column;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 8rpx;
}

.inspection-no {
  font-size: 30rpx;
  font-weight: 600;
  color: #1a2332;
}

.wo-no {
  font-size: 24rpx;
  color: #8492a6;
  margin-top: 6rpx;
}

.expand-icon {
  font-size: 24rpx;
  color: #b0b8c1;
}

/* 结果标签 */
.result-tag {
  font-size: 24rpx;
  padding: 6rpx 16rpx;
  border-radius: 8rpx;
  font-weight: 500;
  flex-shrink: 0;
}

.result-tag--lg {
  font-size: 28rpx;
  padding: 8rpx 24rpx;
}

.qc--pass { color: #27ae60; background: #eafaf1; }
.qc--fail { color: #e74c3c; background: #fdedec; }
.qc--pending { color: #f39c12; background: #fef9e7; }

.card-body {
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}

.info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.info-label {
  font-size: 24rpx;
  color: #8492a6;
}

.info-value {
  font-size: 24rpx;
  color: #3c4a5c;
}

/* ===== 展开明细 ===== */
.card-detail {
  margin-top: 20rpx;
  padding-top: 20rpx;
  border-top: 1rpx solid #f0f2f5;
}

.detail-title {
  font-size: 26rpx;
  font-weight: 600;
  color: #3c4a5c;
  margin-bottom: 16rpx;
}

.detail-item {
  background: #f7f8fa;
  border-radius: 8rpx;
  padding: 16rpx 20rpx;
  margin-bottom: 12rpx;
}

.detail-item-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8rpx;
}

.detail-item-name {
  font-size: 26rpx;
  font-weight: 500;
  color: #1a2332;
}

.detail-item-result {
  font-size: 22rpx;
  padding: 4rpx 12rpx;
  border-radius: 6rpx;
}

.detail-item-standard,
.detail-item-actual {
  font-size: 22rpx;
  color: #8492a6;
  display: block;
  margin-top: 4rpx;
}

/* ===== 底部新建按钮 ===== */
.bottom-bar {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 20rpx 32rpx;
  padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
  background: #ffffff;
  box-shadow: 0 -2rpx 16rpx rgba(0, 0, 0, 0.04);
}

.create-btn {
  width: 100%;
  height: 88rpx;
  line-height: 88rpx;
  background: #2d63ff;
  color: #ffffff;
  font-size: 30rpx;
  font-weight: 600;
  border-radius: 12rpx;
  border: none;
}

.create-btn::after { border: none; }
.create-btn:active { opacity: 0.85; }

/* ===== 弹窗 ===== */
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
  border-radius: 24rpx 24rpx 0 0;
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
  border-bottom: 1rpx solid #f0f2f5;
  flex-shrink: 0;
}

.modal-title {
  font-size: 32rpx;
  font-weight: 600;
  color: #1a2332;
}

.modal-close {
  font-size: 40rpx;
  color: #b0b8c1;
  padding: 8rpx;
}

.modal-body {
  padding: 28rpx 32rpx;
  flex: 1;
  overflow-y: auto;
  max-height: 60vh;
}

.modal-footer {
  display: flex;
  gap: 20rpx;
  padding: 24rpx 32rpx;
  border-top: 1rpx solid #f0f2f5;
  flex-shrink: 0;
}

.modal-btn {
  flex: 1;
  height: 80rpx;
  line-height: 80rpx;
  font-size: 28rpx;
  border-radius: 12rpx;
  border: none;
}

.modal-btn::after { border: none; }

.modal-btn--cancel {
  background: #f0f2f5;
  color: #3c4a5c;
}

.modal-btn--confirm {
  background: #2d63ff;
  color: #ffffff;
}

.modal-btn--confirm[disabled] {
  opacity: 0.5;
}

/* ===== 表单 ===== */
.form-item {
  margin-bottom: 24rpx;
}

.form-label {
  display: block;
  font-size: 28rpx;
  font-weight: 600;
  color: #3c4a5c;
  margin-bottom: 16rpx;
}

.form-required {
  color: #e74c3c;
}

.form-picker {
  width: 100%;
  height: 80rpx;
  line-height: 80rpx;
  background: #f7f8fa;
  border-radius: 10rpx;
  padding: 0 24rpx;
  font-size: 28rpx;
  color: #1a2332;
  box-sizing: border-box;
}

.form-input {
  width: 100%;
  height: 80rpx;
  background: #f7f8fa;
  border-radius: 10rpx;
  padding: 0 24rpx;
  font-size: 28rpx;
  color: #1a2332;
  box-sizing: border-box;
}

.form-input--small {
  height: 64rpx;
  font-size: 26rpx;
  margin-top: 12rpx;
}

/* ===== 质检项区域 ===== */
.inspection-items-section {
  margin-top: 12rpx;
}

.section-title {
  display: block;
  font-size: 28rpx;
  font-weight: 600;
  color: #3c4a5c;
  margin-bottom: 20rpx;
  padding-top: 16rpx;
  border-top: 1rpx solid #f0f2f5;
}

.qc-item-block {
  background: #f7f8fa;
  border-radius: 10rpx;
  padding: 20rpx;
  margin-bottom: 16rpx;
}

.qc-item-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10rpx;
}

.qc-item-name {
  font-size: 28rpx;
  font-weight: 500;
  color: #1a2332;
  flex: 1;
}

.qc-item-result-toggle {
  display: flex;
  gap: 8rpx;
}

.result-opt {
  font-size: 24rpx;
  padding: 8rpx 18rpx;
  border-radius: 8rpx;
  border: 2rpx solid transparent;
  background: #ffffff;
  color: #8492a6;
}

.result-opt--pass.result-opt--active {
  color: #27ae60;
  background: #eafaf1;
  border-color: #27ae60;
}

.result-opt--fail.result-opt--active {
  color: #e74c3c;
  background: #fdedec;
  border-color: #e74c3c;
}

.qc-item-standard {
  font-size: 24rpx;
  color: #8492a6;
  display: block;
}

/* 综合判定 */
.overall-result {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
  padding: 20rpx 0 8rpx;
}

.overall-label {
  font-size: 28rpx;
  font-weight: 600;
  color: #3c4a5c;
}

/* 空质检项提示 */
.empty-items {
  padding: 40rpx 20rpx;
  text-align: center;
}

.empty-items-text {
  font-size: 26rpx;
  color: #b0b8c1;
}
</style>
