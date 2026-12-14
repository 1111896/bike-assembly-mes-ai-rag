<template>
  <view class="preference-page">
    <view class="preference-header">
      <text class="eyebrow">PERSONAL WORKSPACE</text>
      <text class="page-title">个性化工作台</text>
      <text class="page-subtitle">{{ userStore.nickname || userStore.username }} · {{ roleLabel }} · 选择首页常用功能并调整顺序</text>
    </view>

    <view class="preference-content">
      <view class="section-title-row"><text class="section-title">可用功能</text><text class="section-count">{{ draftKeys.length }} 项已选</text></view>
      <view v-if="availableItems.length" class="preference-list">
        <view v-for="item in availableItems" :key="item.key" class="preference-row" :class="{ selected: draftKeys.includes(item.key) }">
          <view class="preference-select" role="checkbox" :aria-checked="draftKeys.includes(item.key)" @click="toggle(item.key)">
            <view class="check-box"><view v-if="draftKeys.includes(item.key)" class="check-mark" /></view>
            <view class="preference-copy"><text class="item-title">{{ item.title }}</text><text class="item-desc">{{ item.desc }}</text></view>
          </view>
          <view v-if="draftKeys.includes(item.key)" class="order-actions">
            <button class="order-button" :disabled="draftKeys.indexOf(item.key) === 0" aria-label="上移" @click="move(item.key, -1)">上移</button>
            <button class="order-button" :disabled="draftKeys.indexOf(item.key) === draftKeys.length - 1" aria-label="下移" @click="move(item.key, 1)">下移</button>
          </view>
        </view>
      </view>
      <view v-else class="empty-state"><text>当前账号没有可配置的首页功能</text></view>

      <view class="action-row">
        <button class="reset-button" :disabled="saving" @click="resetDefaults">恢复默认</button>
        <button class="save-button" :loading="saving" :disabled="saving || !draftKeys.length" @click="save">保存设置</button>
      </view>
      <text class="privacy-note">设置只调整首页入口显示，不会改变账号权限。</text>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { getHomePreferenceApi, saveHomePreferenceApi, type ShortcutKey } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { hasPermission } from '@/utils/permission'

const catalog = [
  { key: 'workOrder', title: '我的工单', desc: '查看与处理生产工单', permission: 'app:work-order:view' },
  { key: 'workProcess', title: '工序报工', desc: '生产工序进度上报', permission: 'app:work-process:view' },
  { key: 'inspection', title: '质量检验', desc: '质检结果录入与查询', permission: 'app:inspection:view' },
  { key: 'andon', title: '安灯告警', desc: '异常事件快速上报', permission: 'app:andon:view' },
  { key: 'repair', title: '设备报修', desc: '设备故障报修处理', permission: 'app:repair:view' },
  { key: 'inventory', title: '库存查询', desc: '物料库存实时查询', permission: 'app:inventory:view' },
  { key: 'aiAssistant', title: 'AI 助手', desc: '询问生产知识与作业问题', permission: 'app:ai:view' },
] as const
const userStore = useUserStore()
const remoteKeys = ref<ShortcutKey[]>([])
const draftKeys = ref<ShortcutKey[]>([])
const saving = ref(false)
const availableItems = computed(() => catalog.filter(item => hasPermission(item.permission)))
const roleLabel = computed(() => ({
  1: '系统管理员', 2: '生产计划员', 3: '生产操作员', 4: '质量检验员',
  5: '设备维修员', 6: '普通查看用户', 7: '仓库管理员',
} as Record<number, string>)[userStore.userInfo?.roleId || 0] || `角色 ${userStore.userInfo?.roleId || '-'}`)

onShow(() => { void loadPreference() })

async function loadPreference() {
  try {
    remoteKeys.value = (await getHomePreferenceApi()).shortcutKeys || []
  } catch {
    remoteKeys.value = []
  }
  const allowed = new Set(availableItems.value.map(item => item.key))
  const saved = remoteKeys.value.filter(key => allowed.has(key))
  draftKeys.value = saved.length ? [...saved] : availableItems.value.map(item => item.key)
}

function toggle(key: ShortcutKey) {
  if (draftKeys.value.includes(key)) draftKeys.value = draftKeys.value.filter(item => item !== key)
  else draftKeys.value = [...draftKeys.value, key]
}

function move(key: ShortcutKey, offset: number) {
  const index = draftKeys.value.indexOf(key)
  const target = index + offset
  if (index < 0 || target < 0 || target >= draftKeys.value.length) return
  const keys = [...draftKeys.value]
  ;[keys[index], keys[target]] = [keys[target], keys[index]]
  draftKeys.value = keys
}

function resetDefaults() {
  draftKeys.value = availableItems.value.map(item => item.key)
}

async function save() {
  if (!draftKeys.value.length) {
    uni.showToast({ title: '请至少保留一个常用功能', icon: 'none' })
    return
  }
  const allowed = new Set(availableItems.value.map(item => item.key))
  const hiddenForThisClient = remoteKeys.value.filter(key => !allowed.has(key))
  saving.value = true
  try {
    const result = await saveHomePreferenceApi([...draftKeys.value, ...hiddenForThisClient])
    remoteKeys.value = result.shortcutKeys
    uni.showToast({ title: '工作台设置已保存', icon: 'success' })
    setTimeout(() => uni.navigateBack(), 350)
  } catch {
    // Request layer reports the API error.
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.preference-page { min-height: 100vh; padding-bottom: env(safe-area-inset-bottom); background: #f3f6fb; }
.preference-header { display: flex; flex-direction: column; padding: 44rpx 32rpx 38rpx; background: #173b68; }
.eyebrow { color: rgba(255,255,255,.55); font-size: 19rpx; }
.page-title { margin-top: 12rpx; color: #fff; font-size: 38rpx; font-weight: 700; }
.page-subtitle { margin-top: 10rpx; color: rgba(255,255,255,.75); font-size: 23rpx; }
.preference-content { padding: 28rpx; }
.section-title-row { display: flex; align-items: center; justify-content: space-between; margin: 0 4rpx 16rpx; }
.section-title { color: #253248; font-size: 27rpx; font-weight: 700; }
.section-count { color: #718096; font-size: 22rpx; }
.preference-list { overflow: hidden; border: 1rpx solid #e4eaf2; border-radius: 12rpx; background: #fff; }
.preference-row { display: flex; min-height: 112rpx; align-items: center; justify-content: space-between; padding: 16rpx 20rpx; border-bottom: 1rpx solid #edf1f5; }
.preference-row:last-child { border-bottom: 0; }
.preference-row.selected { background: #fbfdff; }
.preference-select { display: flex; min-width: 0; flex: 1; align-items: center; }
.check-box { display: flex; width: 34rpx; height: 34rpx; flex: 0 0 auto; align-items: center; justify-content: center; margin-right: 18rpx; border: 2rpx solid #b8c3d1; border-radius: 7rpx; background: #fff; }
.selected .check-box { border-color: #2563eb; background: #2563eb; }
.check-mark { width: 12rpx; height: 19rpx; border-right: 4rpx solid #fff; border-bottom: 4rpx solid #fff; transform: rotate(45deg) translate(-2rpx, -2rpx); }
.preference-copy { display: flex; min-width: 0; flex-direction: column; }
.item-title { color: #263348; font-size: 27rpx; font-weight: 600; }
.item-desc { margin-top: 6rpx; color: #8793a3; font-size: 21rpx; }
.order-actions { display: flex; gap: 10rpx; margin-left: 12rpx; }
.order-button { min-width: 66rpx; height: 58rpx; padding: 0 10rpx; border: 1rpx solid #dce4ee; border-radius: 10rpx; color: #44556d; background: #fff; font-size: 21rpx; line-height: 58rpx; }
.order-button[disabled] { opacity: .35; }
.action-row { display: flex; gap: 16rpx; margin-top: 28rpx; }
.reset-button, .save-button { height: 84rpx; flex: 1; border-radius: 12rpx; font-size: 26rpx; line-height: 84rpx; }
.reset-button { border: 1rpx solid #d9e1eb; color: #526176; background: #fff; }
.save-button { color: #fff; background: #2563eb; }
.save-button[disabled] { opacity: .55; }
.privacy-note { display: block; margin-top: 18rpx; color: #8b96a5; text-align: center; font-size: 21rpx; }
.empty-state { padding: 44rpx 20rpx; border: 1rpx solid #e4eaf2; border-radius: 12rpx; color: #7d8999; background: #fff; text-align: center; font-size: 23rpx; }
</style>
