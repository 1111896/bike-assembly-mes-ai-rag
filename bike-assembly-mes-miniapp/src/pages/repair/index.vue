<template>
  <view class="repair-page">
    <!-- 顶部摘要 -->
    <view class="summary-bar">
      <view class="summary-item">
        <text class="summary-num">{{ summary.total }}</text>
        <text class="summary-label">全部工单</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--pending">{{ summary.pending }}</text>
        <text class="summary-label">待维修</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--processing">{{ summary.processing }}</text>
        <text class="summary-label">维修中</text>
      </view>
      <view class="summary-item">
        <text class="summary-num summary-num--done">{{ summary.done }}</text>
        <text class="summary-label">已完成</text>
      </view>
    </view>

    <!-- 数据范围筛选 -->
    <view class="filter-bar scope-bar">
      <scroll-view scroll-x class="status-scroll">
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
      <text class="empty-title">暂无维修工单</text>
      <text class="empty-desc">点击下方按钮提交报修</text>
    </view>

    <!-- 维修单列表 -->
    <view v-else class="repair-list">
      <view
        v-for="repair in filteredList"
        :key="repair.repairId"
        class="repair-card"
        :class="'card--' + repair.status"
      >
        <view class="card-header">
          <view class="header-left">
            <text class="equipment-name">{{ getEquipmentName(repair.equipmentId) }}</text>
            <text class="repair-id">#{{ repair.repairId }}</text>
          </view>
          <text class="status-tag" :class="getRepairStatusClass(repair.status)">
            {{ getRepairStatusLabel(repair.status) }}
          </text>
        </view>

        <view class="fault-block">
          <text class="fault-label">故障描述</text>
          <text class="fault-desc">{{ repair.faultDesc }}</text>
        </view>

        <view class="card-body">
          <view class="info-row">
            <text class="info-label">报修人</text>
            <text class="info-value">{{ repair.reportUser || '—' }}</text>
          </view>
          <view class="info-row">
            <text class="info-label">报修时间</text>
            <text class="info-value">{{ formatTime(repair.reportTime) }}</text>
          </view>
          <view class="info-row" v-if="repair.repairUser">
            <text class="info-label">维修人</text>
            <text class="info-value">{{ repair.repairUser }}</text>
          </view>
          <view class="info-row" v-if="repair.finishTime">
            <text class="info-label">完成时间</text>
            <text class="info-value">{{ formatTime(repair.finishTime) }}</text>
          </view>
          <view class="info-row" v-if="repair.resultDesc">
            <text class="info-label">维修结果</text>
            <text class="info-value info-value--result">{{ repair.resultDesc }}</text>
          </view>
        </view>

        <view class="card-actions" v-if="repair.status !== '2' && hasPermission('app:repair:handle')">
          <button
            v-if="repair.status === '0'"
            class="action-btn action-btn--start"
            @click="handleStartRepair(repair)"
          >
            接单维修
          </button>
          <button
            v-if="repair.status === '1'"
            class="action-btn action-btn--done"
            @click="openFinishForm(repair)"
          >
            维修完成
          </button>
        </view>
      </view>
    </view>

    <!-- 底部报修按钮 -->
    <view v-if="hasPermission('app:repair:create')" class="bottom-fixed-bar">
      <button class="create-btn create-btn--danger" @click="openCreateForm">+ 提交报修</button>
    </view>

    <!-- ========== 新建报修弹窗 ========== -->
    <view v-if="showCreateForm" class="modal-mask" @click="showCreateForm = false">
      <view class="modal-panel" @click.stop>
        <view class="modal-header">
          <text class="modal-title">提交报修</text>
          <text class="modal-close" @click="showCreateForm = false">✕</text>
        </view>
        <view class="modal-body">
          <view class="form-item">
            <text class="form-label">设备 <text class="form-required">*</text></text>
            <picker
              mode="selector"
              :range="equipmentOptions"
              range-key="label"
              @change="(e: any) => (createForm.equipmentId = equipmentOptions[e.detail.value]?.value ?? 0)"
            >
              <view class="form-picker">
                {{ createForm.equipmentId ? getEquipmentName(createForm.equipmentId) : '请选择设备' }}
              </view>
            </picker>
          </view>
          <view class="form-item">
            <text class="form-label">故障描述 <text class="form-required">*</text></text>
            <textarea
              class="form-textarea"
              v-model="createForm.faultDesc"
              placeholder="请详细描述设备故障现象"
              placeholder-style="color: #c9cdd4"
              :maxlength="255"
            />
          </view>
        </view>
        <view class="modal-footer">
          <button class="modal-btn modal-btn--cancel" @click="showCreateForm = false">取消</button>
          <button class="modal-btn modal-btn--danger" :disabled="submitting || !canCreate" @click="submitCreate">
            {{ submitting ? '提交中...' : '确认提交' }}
          </button>
        </view>
      </view>
    </view>

    <!-- ========== 维修完成弹窗 ========== -->
    <view v-if="showFinishForm" class="modal-mask" @click="showFinishForm = false">
      <view class="modal-panel" @click.stop>
        <view class="modal-header">
          <text class="modal-title">维修完成</text>
          <text class="modal-close" @click="showFinishForm = false">✕</text>
        </view>
        <view class="modal-body">
          <view class="form-item">
            <text class="form-label">设备</text>
            <text class="form-readonly">{{ finishingRepair ? getEquipmentName(finishingRepair.equipmentId) : '' }}</text>
          </view>
          <view class="form-item">
            <text class="form-label">维修结果 <text class="form-required">*</text></text>
            <textarea
              class="form-textarea"
              v-model="finishForm.resultDesc"
              placeholder="请填写维修处理结果"
              placeholder-style="color: #c9cdd4"
              :maxlength="255"
            />
          </view>
        </view>
        <view class="modal-footer">
          <button class="modal-btn modal-btn--cancel" @click="showFinishForm = false">取消</button>
          <button class="modal-btn modal-btn--confirm" :disabled="submitting || !finishForm.resultDesc" @click="submitFinish">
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
import { getRepairListApi, createRepairApi, updateRepairApi } from '@/api/repair'
import { getBaseEquipmentListApi } from '@/api/reference'
import { getRepairStatusLabel, getRepairStatusClass } from '@/types/repair'
import type { EqmRepairOrderVO } from '@/types/repair'
import type { BaseEquipmentVO } from '@/types/reference'

const userStore = useUserStore()

const loading = ref(false)
const loadError = ref('')
const submitting = ref(false)

const repairList = ref<EqmRepairOrderVO[]>([])
const equipmentRefs = ref<BaseEquipmentVO[]>([])

const filterStatus = ref('')
const activeScope = ref('mine')

const scopeFilters = computed(() => {
  const base = [
    { label: '我提交的', value: 'mine' },
    { label: '待我维修', value: 'pending' },
  ]
  if (hasAllDataScope()) {
    base.push({ label: '全部', value: 'all' })
  }
  return base
})

const statusFilters = [
  { label: '全部', value: '' },
  { label: '待维修', value: '0' },
  { label: '维修中', value: '1' },
  { label: '已完成', value: '2' },
]

const showCreateForm = ref(false)
const showFinishForm = ref(false)
const finishingRepair = ref<EqmRepairOrderVO | null>(null)

const createForm = reactive({
  equipmentId: 0,
  faultDesc: '',
})

const finishForm = reactive({
  resultDesc: '',
})

const summary = computed(() => {
  const total = repairList.value.length
  const pending = repairList.value.filter((r) => r.status === '0').length
  const processing = repairList.value.filter((r) => r.status === '1').length
  const done = repairList.value.filter((r) => r.status === '2').length
  return { total, pending, processing, done }
})

const filteredList = computed(() => {
  let list = repairList.value
  if (filterStatus.value !== '') {
    list = list.filter((r) => r.status === filterStatus.value)
  }
  return [...list].sort((a, b) => {
    if (a.reportTime && b.reportTime) return b.reportTime.localeCompare(a.reportTime)
    return 0
  })
})

const equipmentOptions = computed(() =>
  equipmentRefs.value.map((e) => ({ label: e.equipmentName, value: e.equipmentId })),
)

const canCreate = computed(() => {
  return createForm.equipmentId > 0 && createForm.faultDesc.trim().length > 0
})

onShow(() => {
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  if (!hasPermission('app:repair:view')) {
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
    const [repairs, equipment] = await Promise.all([
      getRepairListApi(),
      getBaseEquipmentListApi(),
    ])
    repairList.value = repairs
    equipmentRefs.value = equipment
  } catch {
    loadError.value = '数据加载失败，请检查网络后重试'
  } finally {
    loading.value = false
  }
}

function getEquipmentName(equipmentId: number): string {
  const e = equipmentRefs.value.find((e) => e.equipmentId === equipmentId)
  return e ? e.equipmentName : `设备#${equipmentId}`
}

function formatTime(s: string | null): string {
  if (!s) return '—'
  return s.substring(0, 16).replace('T', ' ')
}

async function handleStartRepair(repair: EqmRepairOrderVO): Promise<void> {
  uni.showModal({
    title: '接单维修',
    content: `确认接单维修「${getEquipmentName(repair.equipmentId)}」？`,
    success: async (res) => {
      if (!res.confirm) return
      submitting.value = true
      try {
        await updateRepairApi(repair.repairId, { status: '1' })
        uni.showToast({ title: '已接单', icon: 'success' })
        await fetchData()
      } catch {
        // error handled by request layer
      } finally {
        submitting.value = false
      }
    },
  })
}

function openFinishForm(repair: EqmRepairOrderVO): void {
  finishingRepair.value = repair
  finishForm.resultDesc = ''
  showFinishForm.value = true
}

async function submitFinish(): Promise<void> {
  if (!finishForm.resultDesc.trim() || !finishingRepair.value) return

  submitting.value = true
  try {
    await updateRepairApi(finishingRepair.value.repairId, {
      status: '2',
      resultDesc: finishForm.resultDesc,
      finishTime: new Date().toISOString(),
    })
    uni.showToast({ title: '维修完成', icon: 'success' })
    showFinishForm.value = false
    finishingRepair.value = null
    await fetchData()
  } catch {
    // error handled by request layer
  } finally {
    submitting.value = false
  }
}

function openCreateForm(): void {
  createForm.equipmentId = 0
  createForm.faultDesc = ''
  showCreateForm.value = true
}

async function submitCreate(): Promise<void> {
  if (!canCreate.value) return

  submitting.value = true
  try {
    await createRepairApi({
      equipmentId: createForm.equipmentId,
      faultDesc: createForm.faultDesc.trim(),
    })
    uni.showToast({ title: '报修提交成功', icon: 'success' })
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
.repair-page {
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

/* ========== 维修单列表 ========== */
.repair-list { padding: 16rpx 28rpx; }

.repair-card {
  background: #ffffff;
  border-radius: 20rpx;
  padding: 28rpx;
  margin-bottom: 16rpx;
  border: 1rpx solid #eef0f5;
  border-left: 4rpx solid #86909c;
}

.card--0 { border-left-color: #f53f3f; }
.card--1 { border-left-color: #ff7d00; }
.card--2 { border-left-color: #00b42a; }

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

.equipment-name {
  font-size: 30rpx;
  font-weight: 600;
  color: #1d2129;
}

.repair-id {
  font-size: 24rpx;
  color: #86909c;
  margin-top: 4rpx;
}

.status-tag {
  font-size: 22rpx;
  padding: 6rpx 14rpx;
  border-radius: 8rpx;
  font-weight: 500;
}

.repair--pending { color: #f53f3f; background: #fef0f0; }
.repair--processing { color: #ff7d00; background: #fff7ed; }
.repair--done { color: #00b42a; background: #e8f8ec; }

/* 故障块 */
.fault-block {
  background: #fff7ed;
  border-radius: 12rpx;
  padding: 16rpx 20rpx;
  margin-bottom: 16rpx;
}

.fault-label {
  font-size: 22rpx;
  color: #ff7d00;
  display: block;
  margin-bottom: 6rpx;
  font-weight: 500;
}

.fault-desc {
  font-size: 28rpx;
  color: #1d2129;
  line-height: 1.5;
}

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

.info-value--result {
  color: #00b42a;
  font-weight: 500;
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

/* ========== 底部报修按钮 ========== */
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
.modal-btn--confirm { background: #2d63ff; color: #ffffff; }
.modal-btn--danger { background: #f53f3f; color: #ffffff; }
.modal-btn--confirm[disabled],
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

.form-textarea {
  width: 100%;
  min-height: 160rpx;
  background: #f7f8fa;
  border-radius: 16rpx;
  padding: 20rpx 24rpx;
  font-size: 28rpx;
  color: #1d2129;
  box-sizing: border-box;
}

.form-readonly {
  display: block;
  font-size: 28rpx;
  color: #86909c;
  padding: 20rpx 0;
}
</style>
