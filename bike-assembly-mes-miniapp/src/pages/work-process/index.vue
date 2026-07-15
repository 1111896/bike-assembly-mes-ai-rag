<template>
  <view class="wp-page">
    <!-- 顶部摘要 -->
    <view class="summary-bar">
      <view class="summary-item">
        <text class="summary-num">{{ summary.total }}</text>
        <text class="summary-label">全部记录</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--active">{{ summary.inProgress }}</text>
        <text class="summary-label">进行中</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--done">{{ summary.completed }}</text>
        <text class="summary-label">已完成</text>
      </view>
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
      <scroll-view scroll-x class="status-scroll">
        <view
          v-for="s in statusFilters"
          :key="s.value"
          class="filter-tag"
          :class="{ 'filter-tag--active': filterStatus === s.value }"
          @click="filterStatus = s.value"
        >
          {{ s.label }}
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
      <text class="state-icon">🔧</text>
      <text class="state-text">暂无工序报工记录</text>
      <text class="state-sub">点击下方按钮新建报工</text>
    </view>

    <!-- 工序记录列表 -->
    <view v-else class="process-list">
      <view
        v-for="proc in filteredList"
        :key="proc.processRecordId"
        class="process-card"
      >
        <!-- 头部：工序名 + 状态 -->
        <view class="card-header">
          <view class="header-left">
            <text class="process-name">{{ getProcessName(proc.processId) }}</text>
            <text class="wo-no">{{ getWorkOrderNo(proc.workOrderId) }}</text>
          </view>
          <text class="status-tag" :class="'status--' + proc.status">
            {{ getWorkProcessStatusLabel(proc.status) }}
          </text>
        </view>

        <!-- 信息行 -->
        <view class="card-body">
          <view class="info-row">
            <text class="info-label">操作人</text>
            <text class="info-value">{{ proc.operator || '—' }}</text>
          </view>
          <view class="info-row">
            <text class="info-label">报工数量</text>
            <text class="info-value">{{ proc.reportQty }}</text>
          </view>
          <view class="info-row">
            <text class="info-label">质检结果</text>
            <text class="info-value" :class="'qc--' + proc.qcResult">{{ getQcResultLabel(proc.qcResult) }}</text>
          </view>
          <view class="info-row">
            <text class="info-label">设备</text>
            <text class="info-value">{{ getEquipmentName(proc.equipmentId) }}</text>
          </view>
          <view class="info-row" v-if="proc.startTime">
            <text class="info-label">开始时间</text>
            <text class="info-value">{{ formatTime(proc.startTime) }}</text>
          </view>
          <view class="info-row" v-if="proc.endTime">
            <text class="info-label">结束时间</text>
            <text class="info-value">{{ formatTime(proc.endTime) }}</text>
          </view>
        </view>

        <!-- 操作按钮 -->
        <view class="card-actions" v-if="proc.status !== '2' && hasPermission('app:work-process:create')">
          <button
            v-if="proc.status === '0'"
            class="action-btn action-btn--start"
            @click="handleStartWork(proc)"
          >
            开始工作
          </button>
          <button
            v-if="proc.status === '1'"
            class="action-btn action-btn--complete"
            @click="openCompleteForm(proc)"
          >
            完成报工
          </button>
        </view>
      </view>
    </view>

    <!-- 底部新建按钮 -->
    <view v-if="hasPermission('app:work-process:create')" class="bottom-bar">
      <button class="create-btn" @click="openCreateForm">+ 新建工序报工</button>
    </view>

    <!-- ========== 新建报工弹窗 ========== -->
    <view v-if="showCreateForm" class="modal-mask" @click="showCreateForm = false">
      <view class="modal-panel" @click.stop>
        <view class="modal-header">
          <text class="modal-title">新建工序报工</text>
          <text class="modal-close" @click="showCreateForm = false">✕</text>
        </view>
        <view class="modal-body">
          <!-- 选择工单 -->
          <view class="form-item">
            <text class="form-label">工单 <text class="form-required">*</text></text>
            <picker
              mode="selector"
              :range="workOrderOptions"
              range-key="label"
              @change="onWorkOrderChange"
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
              @change="onProcessChange"
            >
              <view class="form-picker">
                {{ createForm.processId ? getProcessName(createForm.processId) : '请选择工序' }}
              </view>
            </picker>
          </view>
          <!-- 选择设备 -->
          <view class="form-item">
            <text class="form-label">设备</text>
            <picker
              mode="selector"
              :range="equipmentOptions"
              range-key="label"
              @change="onEquipmentChange"
            >
              <view class="form-picker">
                {{ createForm.equipmentId !== null && createForm.equipmentId !== undefined ? getEquipmentName(createForm.equipmentId) : '请选择设备（选填）' }}
              </view>
            </picker>
          </view>
        </view>
        <view class="modal-footer">
          <button class="modal-btn modal-btn--cancel" @click="showCreateForm = false">取消</button>
          <button class="modal-btn modal-btn--confirm" :disabled="submitting" @click="submitCreate">
            {{ submitting ? '提交中...' : '确认创建' }}
          </button>
        </view>
      </view>
    </view>

    <!-- ========== 完成报工弹窗 ========== -->
    <view v-if="showCompleteForm" class="modal-mask" @click="showCompleteForm = false">
      <view class="modal-panel" @click.stop>
        <view class="modal-header">
          <text class="modal-title">完成报工</text>
          <text class="modal-close" @click="showCompleteForm = false">✕</text>
        </view>
        <view class="modal-body">
          <view class="form-item">
            <text class="form-label">
              {{ getProcessName(completingProc?.processId || 0) }} · {{ getWorkOrderNo(completingProc?.workOrderId || 0) }}
            </text>
          </view>
          <!-- 报工数量 -->
          <view class="form-item">
            <text class="form-label">报工数量 <text class="form-required">*</text></text>
            <input
              class="form-input"
              v-model="completeForm.reportQty"
              type="digit"
              placeholder="请输入报工数量"
              placeholder-style="color: #b0b8c1"
            />
          </view>
          <!-- 质检结果 -->
          <view class="form-item">
            <text class="form-label">质检结果</text>
            <view class="qc-options">
              <view
                v-for="qc in qcOptions"
                :key="qc.value"
                class="qc-option"
                :class="{ 'qc-option--active': completeForm.qcResult === qc.value }"
                @click="completeForm.qcResult = qc.value"
              >
                {{ qc.label }}
              </view>
            </view>
          </view>
        </view>
        <view class="modal-footer">
          <button class="modal-btn modal-btn--cancel" @click="showCompleteForm = false">取消</button>
          <button class="modal-btn modal-btn--confirm" :disabled="submitting" @click="submitComplete">
            {{ submitting ? '提交中...' : '确认完成' }}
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
import { hasPermission, hasAllDataScope } from '@/utils/permission'
import { getWorkProcessListApi, createWorkProcessApi, updateWorkProcessApi } from '@/api/workProcess'
import { getWorkOrderListApi } from '@/api/workOrder'
import { getBaseProcessListApi, getBaseEquipmentListApi } from '@/api/reference'
import { getWorkProcessStatusLabel, getQcResultLabel } from '@/types/workProcess'
import type { WorkProcessVO, WorkProcessDTO } from '@/types/workProcess'
import type { WorkOrderVO } from '@/types/workOrder'
import type { BaseProcessVO, BaseEquipmentVO } from '@/types/reference'

const userStore = useUserStore()

// ==================== 数据状态 ====================

const loading = ref(false)
const loadError = ref('')
const submitting = ref(false)

const processList = ref<WorkProcessVO[]>([])
const workOrderList = ref<WorkOrderVO[]>([])
const processRefs = ref<BaseProcessVO[]>([])
const equipmentRefs = ref<BaseEquipmentVO[]>([])

const filterWorkOrderId = ref<number>(0)
const filterStatus = ref('')
const activeScope = ref('mine')

const scopeFilters = [
  { label: '我的记录', value: 'mine' },
  { label: '全部记录', value: 'all' },
]

const statusFilters = [
  { label: '全部', value: '' },
  { label: '待开始', value: '0' },
  { label: '进行中', value: '1' },
  { label: '已完成', value: '2' },
]

// ==================== 弹窗状态 ====================

const showCreateForm = ref(false)
const showCompleteForm = ref(false)
const completingProc = ref<WorkProcessVO | null>(null)

const createForm = reactive<WorkProcessDTO>({
  workOrderId: undefined,
  processId: undefined,
  equipmentId: null,
})

const completeForm = reactive({
  reportQty: '',
  qcResult: '1',
})

const qcOptions = [
  { label: '合格', value: '1' },
  { label: '不合格', value: '2' },
  { label: '待检', value: '0' },
]

// ==================== 计算属性 ====================

const summary = computed(() => {
  const total = processList.value.length
  const inProgress = processList.value.filter((p) => p.status === '1').length
  const completed = processList.value.filter((p) => p.status === '2').length
  return { total, inProgress, completed }
})

const filteredList = computed(() => {
  let list = processList.value
  if (filterWorkOrderId.value) {
    list = list.filter((p) => p.workOrderId === filterWorkOrderId.value)
  }
  if (filterStatus.value !== '') {
    list = list.filter((p) => p.status === filterStatus.value)
  }
  // 按创建时间降序
  return [...list].sort((a, b) => {
    if (a.createTime && b.createTime) return b.createTime.localeCompare(a.createTime)
    return 0
  })
})

const workOrderOptions = computed(() =>
  workOrderList.value.map((wo) => ({
    label: `${wo.workOrderNo}`,
    value: wo.workOrderId,
  }))
)

const selectedWorkOrderLabel = computed(() => {
  const wo = workOrderList.value.find((w) => w.workOrderId === filterWorkOrderId.value)
  return wo ? wo.workOrderNo : ''
})

const processOptions = computed(() =>
  processRefs.value.map((p) => ({ label: p.processName, value: p.processId }))
)

const equipmentOptions = computed(() => [
  { label: '不选择', value: 0 },
  ...equipmentRefs.value.map((e) => ({ label: e.equipmentName, value: e.equipmentId })),
])

// ==================== 生命周期 ====================

onShow(() => {
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  if (!hasPermission('app:work-process:view')) {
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
    const [processes, orders, processes2, equipment] = await Promise.all([
      getWorkProcessListApi(),
      getWorkOrderListApi(),
      getBaseProcessListApi(),
      getBaseEquipmentListApi(),
    ])
    processList.value = processes
    workOrderList.value = orders
    processRefs.value = processes2
    equipmentRefs.value = equipment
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

function getProcessName(processId: number): string {
  const p = processRefs.value.find((p) => p.processId === processId)
  return p ? p.processName : `工序#${processId}`
}

function getEquipmentName(equipmentId: number | null): string {
  if (!equipmentId) return '—'
  const e = equipmentRefs.value.find((e) => e.equipmentId === equipmentId)
  return e ? e.equipmentName : `设备#${equipmentId}`
}

function formatTime(s: string | null): string {
  if (!s) return '—'
  return s.substring(0, 16).replace('T', ' ')
}

// ==================== 筛选 ====================

function onWorkOrderFilter(e: { detail: { value: number } }): void {
  const idx = e.detail.value
  filterWorkOrderId.value = idx >= 0 ? workOrderOptions.value[idx]?.value ?? 0 : 0
}

// ==================== 操作：开始工作 ====================

async function handleStartWork(proc: WorkProcessVO): Promise<void> {
  uni.showModal({
    title: '开始工作',
    content: `确认开始工序「${getProcessName(proc.processId)}」？`,
    success: async (res) => {
      if (!res.confirm) return
      submitting.value = true
      try {
        await updateWorkProcessApi(proc.processRecordId, {
          status: '1',
          startTime: new Date().toISOString(),
        })
        uni.showToast({ title: '已开始', icon: 'success' })
        await fetchData()
      } catch {
        // 错误已由 request 层展示
      } finally {
        submitting.value = false
      }
    },
  })
}

// ==================== 弹窗：新建报工 ====================

/** picker 选择器回调类型 */
type PickerChangeEvent = { detail: { value: number } }

function onWorkOrderChange(e: PickerChangeEvent): void {
  createForm.workOrderId = workOrderOptions.value[e.detail.value]?.value
}

function onProcessChange(e: PickerChangeEvent): void {
  createForm.processId = processOptions.value[e.detail.value]?.value
}

function onEquipmentChange(e: PickerChangeEvent): void {
  createForm.equipmentId = equipmentOptions.value[e.detail.value]?.value ?? null
}

function openCreateForm(): void {
  createForm.workOrderId = undefined
  createForm.processId = undefined
  createForm.equipmentId = null
  showCreateForm.value = true
}

async function submitCreate(): Promise<void> {
  if (!createForm.workOrderId) {
    uni.showToast({ title: '请选择工单', icon: 'none' })
    return
  }
  if (!createForm.processId) {
    uni.showToast({ title: '请选择工序', icon: 'none' })
    return
  }

  submitting.value = true
  try {
    await createWorkProcessApi({
      workOrderId: createForm.workOrderId,
      processId: createForm.processId,
      equipmentId: createForm.equipmentId && createForm.equipmentId !== 0 ? createForm.equipmentId : null,
      status: '0',
    })
    uni.showToast({ title: '创建成功', icon: 'success' })
    showCreateForm.value = false
    await fetchData()
  } catch {
    // 错误已由 request 层展示
  } finally {
    submitting.value = false
  }
}

// ==================== 弹窗：完成报工 ====================

function openCompleteForm(proc: WorkProcessVO): void {
  completingProc.value = proc
  completeForm.reportQty = ''
  completeForm.qcResult = '1'
  showCompleteForm.value = true
}

async function submitComplete(): Promise<void> {
  if (!completeForm.reportQty || Number(completeForm.reportQty) <= 0) {
    uni.showToast({ title: '请输入有效报工数量', icon: 'none' })
    return
  }
  if (!completingProc.value) return

  submitting.value = true
  try {
    await updateWorkProcessApi(completingProc.value.processRecordId, {
      status: '2',
      endTime: new Date().toISOString(),
      reportQty: Number(completeForm.reportQty),
      qcResult: completeForm.qcResult,
    })
    uni.showToast({ title: '报工完成', icon: 'success' })
    showCompleteForm.value = false
    completingProc.value = null
    await fetchData()
  } catch {
    // 错误已由 request 层展示
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.wp-page {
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

.summary-num--active { color: #2d63ff; }
.summary-num--done { color: #27ae60; }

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
  gap: 12rpx;
  margin-bottom: 4rpx;
}

.filter-picker {
  flex-shrink: 0;
}

.status-scroll {
  display: flex;
  white-space: nowrap;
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
  margin-right: 12rpx;
  flex-shrink: 0;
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

/* ===== 工序列表 ===== */
.process-list {
  padding: 20rpx 24rpx;
}

.process-card {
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
}

.process-name {
  font-size: 30rpx;
  font-weight: 600;
  color: #1a2332;
}

.wo-no {
  font-size: 24rpx;
  color: #8492a6;
  margin-top: 6rpx;
}

/* 状态标签 */
.status-tag {
  font-size: 24rpx;
  padding: 6rpx 16rpx;
  border-radius: 8rpx;
  font-weight: 500;
  flex-shrink: 0;
}

.status--0 { color: #f39c12; background: #fef9e7; }
.status--1 { color: #2d63ff; background: #eaf0ff; }
.status--2 { color: #27ae60; background: #eafaf1; }

.card-body {
  display: flex;
  flex-direction: column;
  gap: 12rpx;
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

.qc--1 { color: #27ae60; }
.qc--2 { color: #e74c3c; }
.qc--0 { color: #f39c12; }

/* 操作按钮 */
.card-actions {
  display: flex;
  justify-content: flex-end;
  gap: 16rpx;
  margin-top: 20rpx;
  padding-top: 20rpx;
  border-top: 1rpx solid #f0f2f5;
}

.action-btn {
  height: 60rpx;
  line-height: 60rpx;
  padding: 0 28rpx;
  font-size: 26rpx;
  border-radius: 30rpx;
  border: none;
}

.action-btn::after { border: none; }

.action-btn--start {
  color: #ffffff;
  background: #2d63ff;
}

.action-btn--complete {
  color: #ffffff;
  background: #27ae60;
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
  max-height: 80vh;
  overflow-y: auto;
  padding-bottom: env(safe-area-inset-bottom);
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 32rpx;
  border-bottom: 1rpx solid #f0f2f5;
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
}

.modal-footer {
  display: flex;
  gap: 20rpx;
  padding: 24rpx 32rpx;
  border-top: 1rpx solid #f0f2f5;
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
  margin-bottom: 28rpx;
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

.qc-options {
  display: flex;
  gap: 20rpx;
}

.qc-option {
  flex: 1;
  height: 72rpx;
  line-height: 72rpx;
  text-align: center;
  font-size: 26rpx;
  color: #3c4a5c;
  background: #f0f2f5;
  border-radius: 10rpx;
  border: 2rpx solid transparent;
}

.qc-option--active {
  color: #2d63ff;
  background: #eaf0ff;
  border-color: #2d63ff;
}
</style>
