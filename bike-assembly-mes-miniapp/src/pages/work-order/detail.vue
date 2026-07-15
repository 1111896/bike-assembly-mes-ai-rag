<template>
  <view class="detail-page">
    <!-- 加载中 -->
    <view v-if="loading" class="state-box">
      <text class="state-text">加载中...</text>
    </view>

    <!-- 参数缺失 -->
    <view v-else-if="paramError" class="state-box">
      <text class="state-text state-text--error">{{ paramError }}</text>
      <button class="state-retry-btn" @click="goBack">返回上一页</button>
    </view>

    <!-- 加载失败 -->
    <view v-else-if="loadError" class="state-box">
      <text class="state-text state-text--error">{{ loadError }}</text>
      <button class="state-retry-btn" @click="fetchDetail">重新加载</button>
    </view>

    <!-- 内容 -->
    <template v-else-if="order">
      <!-- 工单基本信息 -->
      <view class="section">
        <view class="section-header">
          <text class="section-title">工单信息</text>
          <text class="status-tag" :class="'status-tag--' + getWorkOrderStatusClass(order.status)">
            {{ getWorkOrderStatusLabel(order.status) }}
          </text>
        </view>
        <view class="info-grid">
          <view class="info-item">
            <text class="info-label">工单编号</text>
            <text class="info-value">{{ order.workOrderNo }}</text>
          </view>
          <view class="info-item">
            <text class="info-label">订单号</text>
            <text class="info-value">{{ order.orderNo || '—' }}</text>
          </view>
          <view class="info-item">
            <text class="info-label">产品名称</text>
            <text class="info-value">{{ itemName }}</text>
          </view>
          <view class="info-item">
            <text class="info-label">计划数量</text>
            <text class="info-value">{{ order.planQty }} {{ order.unit }}</text>
          </view>
          <view class="info-item">
            <text class="info-label">计划开始</text>
            <text class="info-value">{{ formatDateTime(order.planStartTime) }}</text>
          </view>
          <view class="info-item">
            <text class="info-label">计划结束</text>
            <text class="info-value">{{ formatDateTime(order.planEndTime) }}</text>
          </view>
          <view class="info-item">
            <text class="info-label">创建时间</text>
            <text class="info-value">{{ formatDateTime(order.createTime) }}</text>
          </view>
        </view>
      </view>

      <!-- 工序流转记录 -->
      <view class="section">
        <view class="section-header">
          <text class="section-title">工序流转记录</text>
          <text class="section-count">{{ processes.length }} 条</text>
        </view>

        <!-- 无流转记录 -->
        <view v-if="processes.length === 0" class="empty-process">
          <text class="empty-text">暂无工序流转记录</text>
        </view>

        <!-- 流转记录列表 -->
        <view v-else class="process-list">
          <view
            v-for="(proc, idx) in processes"
            :key="proc.processRecordId"
            class="process-card"
          >
            <view class="process-header">
              <view class="process-step">
                <view class="step-dot" :class="'step-dot--' + proc.status"></view>
                <text class="step-name">{{ getProcessName(proc.processId) }}</text>
              </view>
              <text class="process-status-text">{{ getWorkProcessStatusLabel(proc.status) }}</text>
            </view>
            <view class="process-body">
              <view class="process-info-row">
                <text class="process-label">设备</text>
                <text class="process-value">{{ getEquipmentName(proc.equipmentId) }}</text>
              </view>
              <view class="process-info-row">
                <text class="process-label">操作人</text>
                <text class="process-value">{{ proc.operator || '—' }}</text>
              </view>
              <view class="process-info-row">
                <text class="process-label">报工数量</text>
                <text class="process-value">{{ proc.reportQty }}</text>
              </view>
              <view class="process-info-row">
                <text class="process-label">质检结果</text>
                <text class="process-value" :class="'qc--' + proc.qcResult">
                  {{ getQcResultLabel(proc.qcResult) }}
                </text>
              </view>
              <view class="process-info-row">
                <text class="process-label">开始时间</text>
                <text class="process-value">{{ formatDateTime(proc.startTime) }}</text>
              </view>
              <view class="process-info-row">
                <text class="process-label">结束时间</text>
                <text class="process-value">{{ formatDateTime(proc.endTime) }}</text>
              </view>
            </view>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { getWorkOrderDetailApi } from '@/api/workOrder'
import { getWorkProcessListApi } from '@/api/workProcess'
import { getBaseItemListApi, getBaseProcessListApi, getBaseEquipmentListApi } from '@/api/reference'
import { getWorkOrderStatusLabel, getWorkOrderStatusClass } from '@/types/workOrder'
import { getWorkProcessStatusLabel, getQcResultLabel } from '@/types/workProcess'
import type { WorkOrderVO } from '@/types/workOrder'
import type { WorkProcessVO } from '@/types/workProcess'
import type { BaseItemVO, BaseProcessVO, BaseEquipmentVO } from '@/types/reference'

const userStore = useUserStore()

const loading = ref(true)
const loadError = ref('')
const paramError = ref('')
const workOrderId = ref<number>(0)

const order = ref<WorkOrderVO | null>(null)
const processes = ref<WorkProcessVO[]>([])

/** 参考数据映射 */
const itemMap = ref<Record<number, string>>({})
const processMap = ref<Record<number, string>>({})
const equipmentMap = ref<Record<number, string>>({})

/** 产品名称 */
const itemName = computed(() => {
  if (!order.value) return '—'
  return itemMap.value[order.value.itemId] || `物料#${order.value.itemId}`
})

onLoad((options) => {
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }

  const id = options?.id
  if (!id) {
    paramError.value = '缺少工单 ID，请返回列表页重新进入'
    loading.value = false
    return
  }

  workOrderId.value = Number(id)
  if (isNaN(workOrderId.value)) {
    paramError.value = '工单 ID 格式错误'
    loading.value = false
    return
  }

  fetchDetail()
})

/** 拉取工单详情、工序流转记录和参考数据 */
async function fetchDetail(): Promise<void> {
  loading.value = true
  loadError.value = ''
  try {
    const [orderData, allProcesses, items, procList, equipList] = await Promise.all([
      getWorkOrderDetailApi(workOrderId.value),
      getWorkProcessListApi(),
      getBaseItemListApi(),
      getBaseProcessListApi(),
      getBaseEquipmentListApi(),
    ])

    order.value = orderData

    // 按 workOrderId 筛选工序流转记录，并按创建时间排序
    processes.value = allProcesses
      .filter((p) => p.workOrderId === workOrderId.value)
      .sort((a, b) => {
        // 按 createTime 升序排列
        if (a.createTime && b.createTime) {
          return a.createTime.localeCompare(b.createTime)
        }
        return 0
      })

    // 构建 itemId → itemName 映射
    const im: Record<number, string> = {}
    items.forEach((item: BaseItemVO) => {
      im[item.itemId] = item.itemName
    })
    itemMap.value = im

    // 构建 processId → processName 映射
    const pm: Record<number, string> = {}
    procList.forEach((p: BaseProcessVO) => {
      pm[p.processId] = p.processName
    })
    processMap.value = pm

    // 构建 equipmentId → equipmentName 映射
    const em: Record<number, string> = {}
    equipList.forEach((e: BaseEquipmentVO) => {
      em[e.equipmentId] = e.equipmentName
    })
    equipmentMap.value = em
  } catch {
    loadError.value = '数据加载失败，请检查网络后重试'
  } finally {
    loading.value = false
  }
}

/** 根据 processId 获取工序名称 */
function getProcessName(processId: number): string {
  return processMap.value[processId] || `工序#${processId}`
}

/** 根据 equipmentId 获取设备名称 */
function getEquipmentName(equipmentId: number | null): string {
  if (equipmentId === null) return '—'
  return equipmentMap.value[equipmentId] || `设备#${equipmentId}`
}

/** 格式化日期时间 */
function formatDateTime(s: string | null): string {
  if (!s) return '—'
  // 后端返回 ISO 格式 "2026-07-13T10:30:00"
  return s.substring(0, 16).replace('T', ' ')
}

/** 返回上一页 */
function goBack(): void {
  uni.navigateBack()
}
</script>

<style scoped>
.detail-page {
  min-height: 100vh;
  background: #f0f2f5;
  padding-bottom: env(safe-area-inset-bottom);
}

/* 通用状态 */
.state-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 200rpx 40rpx;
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

/* 区块 */
.section {
  margin: 20rpx 24rpx;
  background: #ffffff;
  border-radius: 12rpx;
  padding: 28rpx;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
}

.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 24rpx;
  padding-bottom: 20rpx;
  border-bottom: 2rpx solid #f0f2f5;
}

.section-title {
  font-size: 30rpx;
  font-weight: 600;
  color: #1a2332;
}

.section-count {
  font-size: 24rpx;
  color: #8492a6;
}

/* 状态标签 */
.status-tag {
  font-size: 24rpx;
  padding: 6rpx 16rpx;
  border-radius: 8rpx;
  font-weight: 500;
}

.status-tag--pending {
  color: #f39c12;
  background: #fef9e7;
}

.status-tag--in-progress {
  color: #2d63ff;
  background: #eaf0ff;
}

.status-tag--completed {
  color: #27ae60;
  background: #eafaf1;
}

.status-tag--closed {
  color: #8492a6;
  background: #f0f2f5;
}

.status-tag--default {
  color: #3c4a5c;
  background: #f0f2f5;
}

/* 信息网格 */
.info-grid {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}

.info-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 18rpx 0;
  border-bottom: 1rpx solid #f7f8fa;
}

.info-item:last-child {
  border-bottom: none;
}

.info-label {
  font-size: 26rpx;
  color: #8492a6;
  flex-shrink: 0;
}

.info-value {
  font-size: 26rpx;
  color: #3c4a5c;
  text-align: right;
  max-width: 440rpx;
  word-break: break-all;
}

/* 工序流转 */
.empty-process {
  padding: 48rpx 0;
  text-align: center;
}

.empty-text {
  font-size: 26rpx;
  color: #b0b8c1;
}

.process-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.process-card {
  background: #f7f8fa;
  border-radius: 10rpx;
  padding: 24rpx;
  border-left: 6rpx solid #2d63ff;
}

.process-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 18rpx;
}

.process-step {
  display: flex;
  align-items: center;
}

.step-dot {
  width: 16rpx;
  height: 16rpx;
  border-radius: 50%;
  margin-right: 12rpx;
  background: #b0b8c1;
}

.step-dot--0 { background: #b0b8c1; }
.step-dot--1 { background: #2d63ff; }
.step-dot--2 { background: #27ae60; }

.step-name {
  font-size: 28rpx;
  font-weight: 600;
  color: #1a2332;
}

.process-status-text {
  font-size: 24rpx;
  color: #8492a6;
}

.process-body {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
}

.process-info-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.process-label {
  font-size: 24rpx;
  color: #8492a6;
}

.process-value {
  font-size: 24rpx;
  color: #3c4a5c;
}

.qc--1 { color: #27ae60; }
.qc--2 { color: #e74c3c; }
.qc--0 { color: #f39c12; }
</style>
