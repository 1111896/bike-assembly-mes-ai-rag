<template>
  <view class="andon-page">
    <!-- 顶部摘要 -->
    <view class="summary-bar">
      <view class="summary-item">
        <text class="summary-num">{{ summary.total }}</text>
        <text class="summary-label">全部告警</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--pending">{{ summary.pending }}</text>
        <text class="summary-label">待处理</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--processing">{{ summary.processing }}</text>
        <text class="summary-label">处理中</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--done">{{ summary.done }}</text>
        <text class="summary-label">已处理</text>
      </view>
    </view>

    <!-- 数据范围筛选 -->
    <view class="filter-bar scope-bar">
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
    <view v-if="loading" class="state-box"><text class="state-text">加载中...</text></view>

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
      <text class="empty-title">暂无告警记录</text>
      <text class="empty-desc">点击下方按钮上报异常</text>
    </view>

    <!-- 告警列表 -->
    <view v-else class="alert-list">
      <view
        v-for="alert in filteredList"
        :key="alert.alertId"
        class="alert-card"
        :class="'card--' + alert.alertLevel"
      >
        <view class="card-header">
          <view class="header-left">
            <text class="alert-no">{{ alert.alertNo }}</text>
            <text class="wo-no" v-if="alert.workOrderId">{{ getWorkOrderNo(alert.workOrderId) }}</text>
          </view>
          <view class="header-tags">
            <text class="level-tag" :class="getAlertLevelClass(alert.alertLevel)">
              {{ getAlertLevelLabel(alert.alertLevel) }}
            </text>
            <text class="status-tag" :class="getAndonStatusClass(alert.status)">
              {{ getAndonStatusLabel(alert.status) }}
            </text>
          </view>
        </view>

        <view class="card-body">
          <view class="info-row">
            <text class="info-label">告警类型</text>
            <text class="info-value info-value--strong">{{ alert.alertType }}</text>
          </view>
          <view class="info-row">
            <text class="info-label">生产单元</text>
            <text class="info-value">{{ getUnitName(alert.unitId) }}</text>
          </view>
          <view class="info-row">
            <text class="info-label">设备</text>
            <text class="info-value">{{ getEquipmentName(alert.equipmentId) }}</text>
          </view>
          <view class="info-row">
            <text class="info-label">告警时间</text>
            <text class="info-value">{{ formatTime(alert.createTime) }}</text>
          </view>
          <view class="info-row" v-if="alert.handleTime">
            <text class="info-label">处理时间</text>
            <text class="info-value">{{ formatTime(alert.handleTime) }}</text>
          </view>
        </view>

        <view class="card-actions" v-if="alert.status !== '2' && hasPermission('app:andon:handle')">
          <button
            v-if="alert.status === '0'"
            class="action-btn action-btn--start"
            @click="handleStart(alert)"
          >
            开始处理
          </button>
          <button
            v-if="alert.status === '1'"
            class="action-btn action-btn--done"
            @click="handleFinish(alert)"
          >
            标记已处理
          </button>
        </view>
      </view>
    </view>

    <!-- 底部上报按钮 -->
    <view v-if="hasPermission('app:andon:create')" class="bottom-fixed-bar">
      <button class="create-btn create-btn--danger" @click="openCreateForm">+ 上报异常</button>
    </view>

    <!-- ========== 新建告警弹窗 ========== -->
    <view v-if="showCreateForm" class="modal-mask" @click="showCreateForm = false">
      <view class="modal-panel" @click.stop>
        <view class="modal-header">
          <text class="modal-title">上报异常</text>
          <text class="modal-close" @click="showCreateForm = false">✕</text>
        </view>
        <scroll-view scroll-y class="modal-body">
          <view class="form-item">
            <text class="form-label">告警类型 <text class="form-required">*</text></text>
            <picker
              mode="selector"
              :range="ALERT_TYPE_OPTIONS"
              @change="(e: any) => (createForm.alertType = ALERT_TYPE_OPTIONS[e.detail.value])"
            >
              <view class="form-picker">
                {{ createForm.alertType || '请选择告警类型' }}
              </view>
            </picker>
          </view>

          <view class="form-item">
            <text class="form-label">告警等级 <text class="form-required">*</text></text>
            <view class="level-options">
              <view
                v-for="lv in alertLevelOptions"
                :key="lv.value"
                class="level-option"
                :class="{ 'level-option--active': createForm.alertLevel === lv.value, ['level-option--' + lv.value]: createForm.alertLevel === lv.value }"
                @click="createForm.alertLevel = lv.value"
              >
                {{ lv.label }}
              </view>
            </view>
          </view>

          <view class="form-item">
            <text class="form-label">关联工单（选填）</text>
            <picker
              mode="selector"
              :range="workOrderOptions"
              range-key="label"
              @change="(e: any) => (createForm.workOrderId = workOrderOptions[e.detail.value]?.value ?? null)"
            >
              <view class="form-picker">
                {{ createForm.workOrderId ? getWorkOrderNo(createForm.workOrderId) : '请选择工单（选填）' }}
              </view>
            </picker>
          </view>

          <view class="form-item">
            <text class="form-label">生产单元（选填）</text>
            <picker
              mode="selector"
              :range="unitOptions"
              range-key="label"
              @change="(e: any) => (createForm.unitId = unitOptions[e.detail.value]?.value ?? null)"
            >
              <view class="form-picker">
                {{ createForm.unitId ? getUnitName(createForm.unitId) : '请选择生产单元（选填）' }}
              </view>
            </picker>
          </view>

          <view class="form-item">
            <text class="form-label">设备（选填）</text>
            <picker
              mode="selector"
              :range="equipmentOptions"
              range-key="label"
              @change="(e: any) => (createForm.equipmentId = equipmentOptions[e.detail.value]?.value ?? null)"
            >
              <view class="form-picker">
                {{ createForm.equipmentId ? getEquipmentName(createForm.equipmentId) : '请选择设备（选填）' }}
              </view>
            </picker>
          </view>
        </scroll-view>
        <view class="modal-footer">
          <button class="modal-btn modal-btn--cancel" @click="showCreateForm = false">取消</button>
          <button class="modal-btn modal-btn--danger" :disabled="submitting || !canSubmit" @click="submitCreate">
            {{ submitting ? '上报中...' : '确认上报' }}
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
import { getAndonListApi, createAndonApi, updateAndonApi } from '@/api/andon'
import { getWorkOrderListApi } from '@/api/workOrder'
import { getBaseEquipmentListApi } from '@/api/reference'
import {
  getAlertLevelLabel,
  getAlertLevelClass,
  getAndonStatusLabel,
  getAndonStatusClass,
  ALERT_TYPE_OPTIONS,
} from '@/types/andon'
import type { AndonAlertVO } from '@/types/andon'
import type { WorkOrderVO } from '@/types/workOrder'
import type { BaseEquipmentVO } from '@/types/reference'

const userStore = useUserStore()

const loading = ref(false)
const loadError = ref('')
const submitting = ref(false)

const alertList = ref<AndonAlertVO[]>([])
const workOrderList = ref<WorkOrderVO[]>([])
const equipmentRefs = ref<BaseEquipmentVO[]>([])
const unitRefs = ref<{ unitId: number; unitName: string }[]>([])

const filterWorkOrderId = ref<number>(0)
const filterStatus = ref('')
const activeScope = ref('mine')

const scopeFilters = computed(() => {
  const base = [
    { label: '我提交的', value: 'mine' },
    { label: '待我处理', value: 'pending' },
  ]
  if (hasAllDataScope()) {
    base.push({ label: '全部', value: 'all' })
  }
  return base
})

const statusFilters = [
  { label: '全部', value: '' },
  { label: '待处理', value: '0' },
  { label: '处理中', value: '1' },
  { label: '已处理', value: '2' },
]

const alertLevelOptions = [
  { label: '一般', value: '1' },
  { label: '紧急', value: '2' },
  { label: '严重', value: '3' },
]

const showCreateForm = ref(false)

const createForm = reactive({
  alertType: '',
  alertLevel: '1',
  workOrderId: null as number | null,
  unitId: null as number | null,
  equipmentId: null as number | null,
})

const summary = computed(() => {
  const total = alertList.value.length
  const pending = alertList.value.filter((a) => a.status === '0').length
  const processing = alertList.value.filter((a) => a.status === '1').length
  const done = alertList.value.filter((a) => a.status === '2').length
  return { total, pending, processing, done }
})

const filteredList = computed(() => {
  let list = alertList.value
  if (filterWorkOrderId.value) {
    list = list.filter((a) => a.workOrderId === filterWorkOrderId.value)
  }
  if (filterStatus.value !== '') {
    list = list.filter((a) => a.status === filterStatus.value)
  }
  return [...list].sort((a, b) => {
    if (a.createTime && b.createTime) return b.createTime.localeCompare(a.createTime)
    return 0
  })
})

const workOrderOptions = computed(() =>
  workOrderList.value.map((wo) => ({ label: `${wo.workOrderNo}`, value: wo.workOrderId })),
)

const selectedWorkOrderLabel = computed(() => {
  const wo = workOrderList.value.find((w) => w.workOrderId === filterWorkOrderId.value)
  return wo ? wo.workOrderNo : ''
})

const equipmentOptions = computed(() =>
  equipmentRefs.value.map((e) => ({ label: e.equipmentName, value: e.equipmentId })),
)

const unitOptions = computed(() =>
  unitRefs.value.map((u) => ({ label: u.unitName, value: u.unitId })),
)

const canSubmit = computed(() => {
  return !!createForm.alertType && !!createForm.alertLevel
})

onShow(() => {
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  if (!hasPermission('app:andon:view')) {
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
    const [alerts, orders, equipment] = await Promise.all([
      getAndonListApi(),
      getWorkOrderListApi(),
      getBaseEquipmentListApi(),
    ])
    alertList.value = alerts
    workOrderList.value = orders
    equipmentRefs.value = equipment

    const unitMap = new Map<number, string>()
    for (const a of alerts) {
      if (a.unitId != null && !unitMap.has(a.unitId)) {
        unitMap.set(a.unitId, `生产单元#${a.unitId}`)
      }
    }
    unitRefs.value = Array.from(unitMap.entries()).map(([unitId, unitName]) => ({
      unitId,
      unitName,
    }))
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

function getEquipmentName(equipmentId: number | null): string {
  if (!equipmentId) return '—'
  const e = equipmentRefs.value.find((e) => e.equipmentId === equipmentId)
  return e ? e.equipmentName : `设备#${equipmentId}`
}

function getUnitName(unitId: number | null): string {
  if (!unitId) return '—'
  const u = unitRefs.value.find((u) => u.unitId === unitId)
  return u ? u.unitName : `单元#${unitId}`
}

function formatTime(s: string | null): string {
  if (!s) return '—'
  return s.substring(0, 16).replace('T', ' ')
}

function onWorkOrderFilter(e: { detail: { value: number } }): void {
  const idx = e.detail.value
  filterWorkOrderId.value = idx >= 0 ? workOrderOptions.value[idx]?.value ?? 0 : 0
}

async function handleStart(alert: AndonAlertVO): Promise<void> {
  uni.showModal({
    title: '开始处理',
    content: `确认开始处理告警「${alert.alertType}」？`,
    success: async (res) => {
      if (!res.confirm) return
      submitting.value = true
      try {
        await updateAndonApi(alert.alertId, { status: '1' })
        uni.showToast({ title: '已开始处理', icon: 'success' })
        await fetchData()
      } catch {
        // error handled by request layer
      } finally {
        submitting.value = false
      }
    },
  })
}

async function handleFinish(alert: AndonAlertVO): Promise<void> {
  uni.showModal({
    title: '标记已处理',
    content: `确认告警「${alert.alertType}」已处理完成？`,
    success: async (res) => {
      if (!res.confirm) return
      submitting.value = true
      try {
        await updateAndonApi(alert.alertId, {
          status: '2',
          handleTime: new Date().toISOString(),
        })
        uni.showToast({ title: '已处理完成', icon: 'success' })
        await fetchData()
      } catch {
        // error handled by request layer
      } finally {
        submitting.value = false
      }
    },
  })
}

function openCreateForm(): void {
  createForm.alertType = ''
  createForm.alertLevel = '1'
  createForm.workOrderId = null
  createForm.unitId = null
  createForm.equipmentId = null
  showCreateForm.value = true
}

async function submitCreate(): Promise<void> {
  if (!canSubmit.value) return

  submitting.value = true
  try {
    await createAndonApi({
      alertType: createForm.alertType,
      alertLevel: createForm.alertLevel,
      workOrderId: createForm.workOrderId,
      unitId: createForm.unitId,
      equipmentId: createForm.equipmentId,
    })
    uni.showToast({ title: '告警上报成功', icon: 'success' })
    showCreateForm.value = false
    await fetchData()
  } catch {
    // error handled by request layer
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.andon-page {
  min-height: 100vh;
  background: #f5f7fa;
  padding-bottom: 120rpx;
}

/* ========== 摘要栏 ========== */
.summary-bar {
  display: flex;
  background: #ffffff;
  padding: 24rpx 20rpx;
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

.summary-num--pending { color: #f53f3f; }
.summary-num--processing { color: #ff7d00; }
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

.filter-picker { flex-shrink: 0; }

.filter-scroll,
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

.state-text { font-size: 28rpx; color: #86909c; }

.state-text--error { color: #f53f3f; margin-bottom: 24rpx; }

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

.state-retry-btn--hover { background: #e8f3ff; }

.retry-text {
  font-size: 26rpx;
  color: #2d63ff;
  font-weight: 500;
}

/* ========== 告警列表 ========== */
.alert-list { padding: 16rpx 28rpx; }

.alert-card {
  background: #ffffff;
  border-radius: 20rpx;
  padding: 28rpx;
  margin-bottom: 16rpx;
  border: 1rpx solid #eef0f5;
  border-left: 4rpx solid #86909c;
}

.card--1 { border-left-color: #2d63ff; }
.card--2 { border-left-color: #ff7d00; }
.card--3 { border-left-color: #f53f3f; }

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16rpx;
}

.header-left {
  display: flex;
  flex-direction: column;
  flex: 1;
}

.alert-no {
  font-size: 28rpx;
  font-weight: 600;
  color: #1d2129;
}

.wo-no {
  font-size: 24rpx;
  color: #86909c;
  margin-top: 6rpx;
}

.header-tags {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8rpx;
}

.level-tag, .status-tag {
  font-size: 22rpx;
  padding: 4rpx 14rpx;
  border-radius: 8rpx;
  font-weight: 500;
}

.level--info { color: #2d63ff; background: #e8f3ff; }
.level--warn { color: #ff7d00; background: #fff7ed; }
.level--critical { color: #f53f3f; background: #fef0f0; }

.andon--pending { color: #f53f3f; background: #fef0f0; }
.andon--processing { color: #ff7d00; background: #fff7ed; }
.andon--done { color: #00b42a; background: #e8f8ec; }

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

.info-value--strong {
  font-weight: 600;
  color: #1d2129;
}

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
  background: #ff7d00;
}

.action-btn--done {
  color: #ffffff;
  background: #00b42a;
}

.action-btn:active { opacity: 0.85; }

/* ========== 底部上报按钮 ========== */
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
  color: #ffffff;
  font-size: 30rpx;
  font-weight: 600;
  border-radius: 16rpx;
  border: none;
}

.create-btn--danger {
  background: #f53f3f;
}

.create-btn:active { opacity: 0.85; }

/* ========== 弹窗 ========== */
.modal-mask {
  position: fixed;
  top: 0; left: 0; right: 0; bottom: 0;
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

.modal-title { font-size: 32rpx; font-weight: 600; color: #1d2129; }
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
  max-height: 60vh;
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

.modal-btn--cancel { background: #f2f3f5; color: #4e5969; }
.modal-btn--danger { background: #f53f3f; color: #ffffff; }
.modal-btn--danger[disabled] { opacity: 0.5; }

/* ========== 表单 ========== */
.form-item { margin-bottom: 24rpx; }

.form-label {
  display: block;
  font-size: 28rpx;
  font-weight: 600;
  color: #1d2129;
  margin-bottom: 14rpx;
}

.form-required { color: #f53f3f; }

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

/* ========== 等级选择 ========== */
.level-options {
  display: flex;
  gap: 16rpx;
}

.level-option {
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

.level-option--active {
  font-weight: 600;
}

.level-option--1.level-option--active {
  color: #ffffff;
  background: #2d63ff;
  border-color: #2d63ff;
}

.level-option--2.level-option--active {
  color: #ffffff;
  background: #ff7d00;
  border-color: #ff7d00;
}

.level-option--3.level-option--active {
  color: #ffffff;
  background: #f53f3f;
  border-color: #f53f3f;
}
</style>
