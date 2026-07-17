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

    <!-- 数据范围筛选 -->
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
      <view class="state-retry-btn" hover-class="state-retry-btn--hover" @click="fetchData">
        <text class="retry-text">重新加载</text>
      </view>
    </view>

    <!-- 空数据 -->
    <view v-else-if="filteredList.length === 0" class="state-box">
      <image class="empty-img" src="/static/icons/empty-box.svg" mode="aspectFit" />
      <text class="empty-title">暂无工序报工记录</text>
      <text class="empty-desc">点击下方按钮新建报工</text>
    </view>

    <!-- 工序记录列表 -->
    <view v-else class="process-list">
      <view
        v-for="proc in filteredList"
        :key="proc.processRecordId"
        class="process-card"
      >
        <view class="card-header">
          <view class="header-left">
            <text class="process-name">{{ getProcessName(proc.processId) }}</text>
            <text class="wo-no">{{ getWorkOrderNo(proc.workOrderId) }}</text>
          </view>
          <text class="status-tag" :class="'status--' + proc.status">
            {{ getWorkProcessStatusLabel(proc.status) }}
          </text>
        </view>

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

        <view class="card-actions" v-if="proc.status !== '2' && hasPermission('app:work-process:create')">
          <!-- 可开工 → 开始工作 -->
          <button
            v-if="proc.status === '9'"
            class="action-btn action-btn--start"
            @click="handleStartWork(proc)"
          >
            开始工作
          </button>
          <!-- 进行中 → 报工(待检) + 报工(完成) -->
          <template v-if="proc.status === '1'">
            <button
              class="action-btn action-btn--qc"
              @click="openCompleteForm(proc, 'qc')"
            >
              报工(待检)
            </button>
            <button
              class="action-btn action-btn--complete"
              @click="openCompleteForm(proc, 'done')"
            >
              报工(完成)
            </button>
          </template>
          <!-- 检验不合格 → 发起返工 -->
          <button
            v-if="proc.status === '5'"
            class="action-btn action-btn--rework"
            @click="handleReworkStart(proc)"
          >
            发起返工
          </button>
          <!-- 返工中 → 返工完成 -->
          <button
            v-if="proc.status === '6'"
            class="action-btn action-btn--rework"
            @click="openReworkCompleteForm(proc)"
          >
            返工完成(报工)
          </button>
        </view>
      </view>
    </view>

    <!-- 底部新建按钮 -->
    <view v-if="hasPermission('app:work-process:create')" class="bottom-fixed-bar">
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
          <view class="form-item">
            <text class="form-label">报工数量 <text class="form-required">*</text></text>
            <input
              class="form-input"
              v-model="completeForm.reportQty"
              type="digit"
              placeholder="请输入报工数量"
              placeholder-style="color: #c9cdd4"
            />
          </view>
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
import {
  getWorkProcessListApi, createWorkProcessApi, updateWorkProcessApi,
  startWorkProcessApi, reportWorkProcessApi, reportCompleteWorkProcessApi,
  reworkStartWorkProcessApi, reworkCompleteWorkProcessApi,
} from '@/api/workProcess'
import { getWorkOrderListApi } from '@/api/workOrder'
import { getBaseProcessListApi, getBaseEquipmentListApi } from '@/api/reference'
import { getWorkProcessStatusLabel, getQcResultLabel } from '@/types/workProcess'
import type { WorkProcessVO, WorkProcessDTO } from '@/types/workProcess'
import type { WorkOrderVO } from '@/types/workOrder'
import type { BaseProcessVO, BaseEquipmentVO } from '@/types/reference'

const userStore = useUserStore()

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
  { label: '可开工', value: '9' },
  { label: '进行中', value: '1' },
  { label: '待检', value: '3' },
  { label: '已完成', value: '2' },
  { label: '检验合格', value: '4' },
  { label: '检验不合格', value: '5' },
  { label: '返工中', value: '6' },
]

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

function onWorkOrderFilter(e: { detail: { value: number } }): void {
  const idx = e.detail.value
  filterWorkOrderId.value = idx >= 0 ? workOrderOptions.value[idx]?.value ?? 0 : 0
}

async function handleStartWork(proc: WorkProcessVO): Promise<void> {
  uni.showModal({
    title: '开始工作',
    content: `确认开始工序「${getProcessName(proc.processId)}」？`,
    success: async (res) => {
      if (!res.confirm) return
      submitting.value = true
      try {
        await startWorkProcessApi(proc.processRecordId)
        uni.showToast({ title: '已开始', icon: 'success' })
        await fetchData()
      } catch {
        // error handled by request layer
      } finally {
        submitting.value = false
      }
    },
  })
}

/** 完成模式：'qc'=报工送检, 'done'=报工完成, 'rework'=返工完成 */
const completeMode = ref<'qc' | 'done' | 'rework'>('done')

function openCompleteForm(proc: WorkProcessVO, mode: 'qc' | 'done' = 'done'): void {
  completingProc.value = proc
  completeForm.reportQty = ''
  completeForm.qcResult = mode === 'qc' ? '0' : '1'
  completeMode.value = mode
  showCompleteForm.value = true
}

async function handleReworkStart(proc: WorkProcessVO): Promise<void> {
  uni.showModal({
    title: '发起返工',
    content: `确认对工序「${getProcessName(proc.processId)}」发起返工？`,
    success: async (res) => {
      if (!res.confirm) return
      submitting.value = true
      try {
        await reworkStartWorkProcessApi(proc.processRecordId)
        uni.showToast({ title: '返工已发起', icon: 'success' })
        await fetchData()
      } catch {
        // error handled by request layer
      } finally {
        submitting.value = false
      }
    },
  })
}

function openReworkCompleteForm(proc: WorkProcessVO): void {
  completingProc.value = proc
  completeForm.reportQty = ''
  completeForm.qcResult = '3' // 待复检
  completeMode.value = 'rework'
  showCompleteForm.value = true
}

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
    // error handled by request layer
  } finally {
    submitting.value = false
  }
}

async function submitComplete(): Promise<void> {
  if (!completeForm.reportQty || Number(completeForm.reportQty) <= 0) {
    uni.showToast({ title: '请输入有效报工数量', icon: 'none' })
    return
  }
  if (!completingProc.value) return

  submitting.value = true
  try {
    const reportQty = Number(completeForm.reportQty)
    if (completeMode.value === 'rework') {
      // 返工完成，回到待检状态
      await reworkCompleteWorkProcessApi(completingProc.value.processRecordId, reportQty)
      uni.showToast({ title: '返工完成，待复检', icon: 'success' })
    } else if (completeMode.value === 'qc') {
      // 报工并送检
      await reportWorkProcessApi(completingProc.value.processRecordId, reportQty)
      uni.showToast({ title: '已报工送检', icon: 'success' })
    } else {
      // 报工完成（无需质检）
      await reportCompleteWorkProcessApi(completingProc.value.processRecordId, reportQty)
      uni.showToast({ title: '报工完成', icon: 'success' })
    }
    showCompleteForm.value = false
    completingProc.value = null
    await fetchData()
  } catch {
    // error handled by request layer
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.wp-page {
  min-height: 100vh;
  background: #f5f7fa;
  padding-bottom: 120rpx;
}

/* ========== 摘要栏 ========== */
.summary-bar {
  display: flex;
  background: #ffffff;
  padding: 24rpx 28rpx;
  justify-content: space-around;
  margin-bottom: 0;
}

.summary-item {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.summary-num {
  font-size: 40rpx;
  font-weight: 700;
  color: #1d2129;
}

.summary-num--active { color: #2d63ff; }
.summary-num--done { color: #00b42a; }

.summary-label {
  font-size: 24rpx;
  color: #86909c;
  margin-top: 4rpx;
}

/* ========== 筛选栏 ========== */
.filter-bar {
  background: #ffffff;
  padding: 12rpx 28rpx 20rpx;
  display: flex;
  align-items: center;
  gap: 12rpx;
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
  color: #4e5969;
  background: #f2f3f5;
  border-radius: 28rpx;
  margin-right: 12rpx;
  flex-shrink: 0;
  transition: all 0.2s ease;
}

.filter-tag--active {
  color: #ffffff;
  background: #2d63ff;
}

/* ========== 通用状态 ========== */
.state-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 140rpx 40rpx;
}

.empty-img {
  width: 120rpx;
  height: 120rpx;
  opacity: 0.25;
  margin-bottom: 24rpx;
}

.empty-title {
  font-size: 28rpx;
  font-weight: 500;
  color: #4e5969;
  margin-bottom: 10rpx;
}

.empty-desc {
  font-size: 24rpx;
  color: #86909c;
}

.state-text {
  font-size: 28rpx;
  color: #86909c;
}

.state-text--error {
  color: #f53f3f;
  margin-bottom: 24rpx;
}

.state-retry-btn {
  width: 220rpx;
  height: 72rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #ffffff;
  border: 1rpx solid #2d63ff;
  border-radius: 16rpx;
}

.state-retry-btn--hover {
  background: #e8f3ff;
}

.retry-text {
  font-size: 26rpx;
  color: #2d63ff;
  font-weight: 500;
}

/* ========== 工序列表 ========== */
.process-list {
  padding: 16rpx 28rpx;
}

.process-card {
  background: #ffffff;
  border-radius: 20rpx;
  padding: 28rpx;
  margin-bottom: 16rpx;
  border: 1rpx solid #eef0f5;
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
  color: #1d2129;
}

.wo-no {
  font-size: 24rpx;
  color: #86909c;
  margin-top: 6rpx;
}

/* 状态标签 */
.status-tag {
  font-size: 22rpx;
  padding: 6rpx 14rpx;
  border-radius: 8rpx;
  font-weight: 500;
  flex-shrink: 0;
}

.status--0 { color: #86909c; background: #f2f3f5; }
.status--1 { color: #2d63ff; background: #e8f3ff; }
.status--2 { color: #00b42a; background: #e8f8ec; }
.status--3 { color: #ff7d00; background: #fff7ed; }
.status--4 { color: #00b42a; background: #e8f8ec; }
.status--5 { color: #f53f3f; background: #ffeceb; }
.status--6 { color: #ff7d00; background: #fff3ed; }
.status--7 { color: #86909c; background: #f2f3f5; }
.status--8 { color: #86909c; background: #f2f3f5; }
.status--9 { color: #2d63ff; background: #e8f3ff; }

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
  color: #86909c;
}

.info-value {
  font-size: 24rpx;
  color: #4e5969;
}

.qc--0 { color: #ff7d00; font-weight: 500; }
.qc--1 { color: #00b42a; font-weight: 500; }
.qc--2 { color: #f53f3f; font-weight: 500; }
.qc--3 { color: #ff7d00; font-weight: 500; }

/* 操作按钮 */
.card-actions {
  display: flex;
  justify-content: flex-end;
  gap: 16rpx;
  margin-top: 20rpx;
  padding-top: 20rpx;
  border-top: 1rpx solid #f2f3f5;
}

.action-btn {
  height: 60rpx;
  line-height: 60rpx;
  padding: 0 28rpx;
  font-size: 26rpx;
  border-radius: 16rpx;
  border: none;
  font-weight: 500;
}

.action-btn--start {
  color: #ffffff;
  background: #2d63ff;
}

.action-btn--complete {
  color: #ffffff;
  background: #00b42a;
}

.action-btn:active {
  opacity: 0.85;
}

/* ========== 底部新建按钮 ========== */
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

.create-btn {
  width: 100%;
  height: 88rpx;
  line-height: 88rpx;
  background: #2d63ff;
  color: #ffffff;
  font-size: 30rpx;
  font-weight: 600;
  border-radius: 16rpx;
  border: none;
}

.create-btn:active { opacity: 0.85; }

/* ========== 弹窗 ========== */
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
  max-height: 80vh;
  overflow-y: auto;
  padding-bottom: env(safe-area-inset-bottom);
}

.modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 32rpx;
  border-bottom: 1rpx solid #f2f3f5;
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
}

.modal-footer {
  display: flex;
  gap: 16rpx;
  padding: 24rpx 32rpx;
  border-top: 1rpx solid #f2f3f5;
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

/* ========== 表单 ========== */
.form-item {
  margin-bottom: 24rpx;
}

.form-label {
  display: block;
  font-size: 28rpx;
  font-weight: 600;
  color: #1d2129;
  margin-bottom: 14rpx;
}

.form-required {
  color: #f53f3f;
}

.form-picker {
  width: 100%;
  height: 88rpx;
  line-height: 88rpx;
  background: #f7f8fa;
  border-radius: 16rpx;
  padding: 0 24rpx;
  font-size: 28rpx;
  color: #1d2129;
  box-sizing: border-box;
}

.form-input {
  width: 100%;
  height: 88rpx;
  background: #f7f8fa;
  border-radius: 16rpx;
  padding: 0 24rpx;
  font-size: 28rpx;
  color: #1d2129;
  box-sizing: border-box;
}

.qc-options {
  display: flex;
  gap: 16rpx;
}

.qc-option {
  flex: 1;
  height: 64rpx;
  line-height: 64rpx;
  text-align: center;
  font-size: 26rpx;
  color: #4e5969;
  background: #f2f3f5;
  border-radius: 16rpx;
  border: 2rpx solid transparent;
  transition: all 0.2s ease;
}

.qc-option--active {
  color: #2d63ff;
  background: #e8f3ff;
  border-color: #2d63ff;
  font-weight: 600;
}
</style>
