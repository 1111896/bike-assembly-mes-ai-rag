<template>
  <view class="home-page">
    <view class="hero-area" :style="{ paddingTop: contentTop + 'px' }">
      <view class="hero-orbit hero-orbit--one" />
      <view class="hero-orbit hero-orbit--two" />
      <view class="top-brand-row">
        <view class="brand-mark">
          <image class="brand-logo" src="/static/logo.png" mode="aspectFit" />
        </view>
        <view class="brand-copy">
          <text class="brand-title">自行车装配 MES</text>
          <text class="brand-subtitle">移动生产作业台</text>
        </view>
        <view class="online-pill">
          <view class="online-dot" />
          <text>在线</text>
        </view>
      </view>

      <view class="operator-card">
        <view class="operator-main">
          <text class="greeting-text">{{ greetingText }}</text>
          <text class="user-name">{{ userStore.nickname || userStore.username || '用户' }}</text>
          <text class="welcome-subtitle">规范作业，及时报工，保障装配质量</text>
        </view>
        <view class="scope-panel" :class="hasAllDataScope() ? 'scope-panel--all' : 'scope-panel--self'">
          <text class="scope-caption">数据范围</text>
          <view class="scope-value-row">
            <view class="scope-dot" />
            <text class="scope-value">{{ hasAllDataScope() ? '全部数据' : '我的数据' }}</text>
          </view>
        </view>
      </view>
    </view>

    <view class="workspace">
      <view class="section-heading">
        <view>
          <text class="section-title">生产作业</text>
          <text class="section-desc">选择功能进入对应业务流程</text>
        </view>
        <view class="section-actions">
          <view class="section-badge">{{ menuItems.length }} 项可用</view>
          <button class="settings-link" @click="openHomePreferences">设置</button>
        </view>
      </view>

      <view class="func-grid">
        <view
          v-for="item in menuItems"
          :key="item.key"
          class="func-card"
          hover-class="func-card--hover"
          :hover-stay-time="70"
          @click="onMenuClick(item)"
        >
          <view class="func-card-top">
            <view class="func-icon-wrap" :style="{ backgroundColor: item.iconBg }">
              <image class="func-icon" :src="item.iconSrc" mode="aspectFit" />
            </view>
            <view class="func-arrow-wrap">
              <image class="func-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
            </view>
          </view>
          <text class="func-title">{{ item.title }}</text>
          <text class="func-desc">{{ item.desc }}</text>
          <view class="func-line" />
        </view>

        <view v-if="menuItems.length === 0 && allMenuItems.length > 0" class="empty-state">
          <view class="empty-icon-wrap">
            <image class="empty-state-icon" src="/static/icons/lock.svg" mode="aspectFit" />
          </view>
          <text class="empty-state-title">暂无可用功能</text>
          <text class="empty-state-desc">当前账号尚未分配移动端操作权限，请联系系统管理员</text>
        </view>
      </view>

      <view class="notice-card">
        <view class="notice-icon"><text>i</text></view>
        <view class="notice-copy">
          <text class="notice-title">作业提示</text>
          <text class="notice-desc">请按工单流程完成报工、质检和异常上报，确保生产记录及时准确。</text>
        </view>
      </view>
    </view>

    <view class="bottom-placeholder" />
    <TabBar />
  </view>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { onShow, onHide } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import { getHomePreferenceApi, type ShortcutKey } from '@/api/auth'
import { updateActiveTab } from '@/stores/tabBar'
import { hasPermission, hasAllDataScope } from '@/utils/permission'
import TabBar from '@/components/tab-bar/index.vue'

import { getCustomContentTop } from '@/utils/customNavigation'

const contentTop = ref(getCustomContentTop())
const userStore = useUserStore()
const shortcutKeys = ref<ShortcutKey[]>([])

let lastRefreshTime = 0
const REFRESH_INTERVAL = 60_000

/** 问候语 */
const greetingText = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了，注意休息'
  if (hour < 9) return '早上好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

/** 功能入口数据 */
interface MenuItem {
  key: string
  iconSrc: string
  iconBg: string
  title: string
  desc: string
  permission: string
}

const iconBasePath = '/static/icons/'

const allMenuItems: MenuItem[] = [
  {
    key: 'workOrder', iconSrc: iconBasePath + 'work-order.svg', iconBg: '#eef2ff',
    title: '我的工单', desc: '查看与处理生产工单', permission: 'app:work-order:view',
  },
  {
    key: 'workProcess', iconSrc: iconBasePath + 'work-process.svg', iconBg: '#eff6ff',
    title: '工序报工', desc: '生产工序进度上报', permission: 'app:work-process:view',
  },
  {
    key: 'inspection', iconSrc: iconBasePath + 'inspection.svg', iconBg: '#f0faf4',
    title: '质量检验', desc: '质检结果录入与查询', permission: 'app:inspection:view',
  },
  {
    key: 'andon', iconSrc: iconBasePath + 'andon.svg', iconBg: '#fff7ed',
    title: '安灯告警', desc: '异常事件快速上报', permission: 'app:andon:view',
  },
  {
    key: 'repair', iconSrc: iconBasePath + 'repair.svg', iconBg: '#f3f0ff',
    title: '设备报修', desc: '设备故障报修处理', permission: 'app:repair:view',
  },
  {
    key: 'inventory', iconSrc: iconBasePath + 'inventory.svg', iconBg: '#fef3f2',
    title: '库存查询', desc: '物料库存实时查询', permission: 'app:inventory:view',
  },
  {
    key: 'aiAssistant', iconSrc: iconBasePath + 'ai-assistant.svg', iconBg: '#edf7f5',
    title: 'AI 助手', desc: '询问生产知识与作业问题', permission: 'app:ai:view',
  },
]

const menuItems = computed<MenuItem[]>(() => {
  const allowed = allMenuItems.filter(item => hasPermission(item.permission))
  const order = shortcutKeys.value.length ? shortcutKeys.value : allowed.map(item => item.key as ShortcutKey)
  const byKey = new Map(allowed.map(item => [item.key, item]))
  return order.flatMap(key => byKey.has(key) ? [byKey.get(key)!] : [])
})

onShow(async () => {
  contentTop.value = getCustomContentTop()
  updateActiveTab()
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  try {
    shortcutKeys.value = (await getHomePreferenceApi()).shortcutKeys || []
  } catch {
    shortcutKeys.value = []
  }
  const now = Date.now()
  if (now - lastRefreshTime > REFRESH_INTERVAL) {
    lastRefreshTime = now
    try {
      await userStore.refreshProfile()
    } catch {
      uni.showToast({ title: '权限信息加载失败，部分功能可能不可用', icon: 'none', duration: 2000 })
    }
  }
})

onHide(() => {
  lastRefreshTime = 0
})

function onMenuClick(item: MenuItem): void {
  const routeMap: Record<string, string> = {
    workOrder: '/pages/work-order/index',
    workProcess: '/pages/work-process/index',
    inspection: '/pages/inspection/index',
    andon: '/pages/andon/index',
    repair: '/pages/repair/index',
    inventory: '/pages/inventory/index',
    aiAssistant: '/pages/ai/index',
  }

  const url = routeMap[item.key]
  if (url) {
    uni.navigateTo({ url })
  } else {
    uni.showToast({ title: `${item.title} — 功能开发中`, icon: 'none' })
  }
}

function openHomePreferences(): void {
  uni.navigateTo({ url: '/pages/home-preferences/index' })
}
</script>

<style scoped>
.home-page {
  min-height: 100vh;
  background: #f3f6fb;
  padding-bottom: env(safe-area-inset-bottom);
}

.hero-area {
  position: relative;
  padding: calc(env(safe-area-inset-top, 0rpx) + 24rpx) 28rpx 32rpx;
  overflow: hidden;
  background: linear-gradient(145deg, #0f2747 0%, #163c70 58%, #1d4f91 100%);
}

.hero-orbit {
  position: absolute;
  border: 1rpx solid rgba(255, 255, 255, 0.1);
  border-radius: 50%;
  pointer-events: none;
}

.hero-orbit--one { width: 360rpx; height: 360rpx; top: -190rpx; right: -100rpx; }
.hero-orbit--two { width: 210rpx; height: 210rpx; right: 38rpx; bottom: -130rpx; }

.top-brand-row { position: relative; z-index: 2; display: flex; align-items: center; }
.brand-mark {
  display: flex; align-items: center; justify-content: center;
  width: 70rpx; height: 70rpx; flex-shrink: 0; border-radius: 18rpx;
  background: rgba(255, 255, 255, 0.12); border: 1rpx solid rgba(255,255,255,.18);
}
.brand-logo { width: 44rpx; height: 44rpx; }
.brand-copy { display: flex; min-width: 0; flex: 1; flex-direction: column; margin-left: 16rpx; }
.brand-title { color: #fff; font-size: 28rpx; font-weight: 700; letter-spacing: 1rpx; }
.brand-subtitle { margin-top: 2rpx; color: rgba(255,255,255,.58); font-size: 21rpx; letter-spacing: 1rpx; }
.online-pill {
  display: flex; align-items: center; padding: 8rpx 16rpx; border-radius: 999rpx;
  background: rgba(15, 23, 42, .2); color: rgba(255,255,255,.82); font-size: 21rpx;
}
.online-dot { width: 10rpx; height: 10rpx; margin-right: 8rpx; border-radius: 50%; background: #4ade80; box-shadow: 0 0 0 6rpx rgba(74,222,128,.12); }

.operator-card {
  position: relative; z-index: 2; display: flex; align-items: stretch; justify-content: space-between;
  margin-top: 36rpx; padding: 30rpx; border: 1rpx solid rgba(255,255,255,.14); border-radius: 28rpx;
  background: rgba(255,255,255,.1); box-shadow: inset 0 1rpx 0 rgba(255,255,255,.08);
  backdrop-filter: blur(12rpx);
}
.operator-main { display: flex; min-width: 0; flex: 1; flex-direction: column; padding-right: 18rpx; }
.greeting-text { color: rgba(255,255,255,.64); font-size: 23rpx; }
.user-name { margin-top: 8rpx; color: #fff; font-size: 40rpx; font-weight: 700; letter-spacing: 1rpx; }
.welcome-subtitle { margin-top: 12rpx; color: rgba(255,255,255,.65); font-size: 22rpx; line-height: 1.55; }
.scope-panel {
  display: flex; width: 174rpx; flex-shrink: 0; flex-direction: column; justify-content: center;
  padding: 18rpx; border-radius: 20rpx; background: rgba(15,23,42,.18);
}
.scope-caption { color: rgba(255,255,255,.5); font-size: 20rpx; }
.scope-value-row { display: flex; align-items: center; margin-top: 10rpx; }
.scope-dot { width: 10rpx; height: 10rpx; margin-right: 9rpx; border-radius: 50%; background: #60a5fa; }
.scope-panel--all .scope-dot { background: #4ade80; }
.scope-value { color: #fff; font-size: 23rpx; font-weight: 600; }

.workspace { position: relative; z-index: 3; margin-top: 0; padding: 0 28rpx; }
.section-heading {
  display: flex; align-items: flex-end; justify-content: space-between; padding: 30rpx 6rpx 22rpx;
}
.section-actions { display: flex; align-items: center; gap: 12rpx; }
.settings-link { min-height: 50rpx; padding: 0 16rpx; border: 1rpx solid #dbe4ef; border-radius: 10rpx; color: #315b91; background: #fff; font-size: 22rpx; line-height: 50rpx; }
.section-heading > view:first-child { display: flex; flex-direction: column; }
.section-title { color: #172033; font-size: 34rpx; font-weight: 700; }
.section-desc { margin-top: 6rpx; color: #7b8aa0; font-size: 23rpx; }
.section-badge { padding: 7rpx 14rpx; border-radius: 999rpx; background: #eaf1ff; color: #2563eb; font-size: 21rpx; font-weight: 600; }

.func-grid { display: flex; flex-wrap: wrap; gap: 18rpx; }
.func-card {
  position: relative; width: calc((100% - 18rpx) / 2); min-height: 236rpx; padding: 24rpx;
  overflow: hidden; border: 1rpx solid #e5ebf3; border-radius: 24rpx; background: #fff;
  box-shadow: 0 8rpx 26rpx rgba(30,64,175,.05); transition: all .18s ease;
}
.func-card--hover { transform: translateY(-4rpx) scale(.985); background: #fbfcff; box-shadow: 0 12rpx 32rpx rgba(30,64,175,.09); }
.func-card-top { display: flex; align-items: flex-start; justify-content: space-between; }
.func-icon-wrap { display: flex; align-items: center; justify-content: center; width: 76rpx; height: 76rpx; border-radius: 20rpx; }
.func-icon { width: 40rpx; height: 40rpx; }
.func-arrow-wrap { display: flex; align-items: center; justify-content: center; width: 42rpx; height: 42rpx; border-radius: 50%; background: #f3f6fa; }
.func-arrow { width: 24rpx; height: 24rpx; opacity: .42; }
.func-title { display: block; margin-top: 23rpx; color: #172033; font-size: 29rpx; font-weight: 700; }
.func-desc { display: block; margin-top: 8rpx; color: #7b8aa0; font-size: 21rpx; line-height: 1.45; }
.func-line { position: absolute; right: 24rpx; bottom: 0; left: 24rpx; height: 5rpx; border-radius: 6rpx 6rpx 0 0; background: #2563eb; opacity: .75; }

.empty-state {
  display: flex; width: 100%; flex-direction: column; align-items: center; padding: 86rpx 32rpx;
  border: 1rpx dashed #d8e0ea; border-radius: 24rpx; background: rgba(255,255,255,.7);
}
.empty-icon-wrap { display: flex; align-items: center; justify-content: center; width: 96rpx; height: 96rpx; border-radius: 26rpx; background: #eef2f7; }
.empty-state-icon { width: 46rpx; height: 46rpx; opacity: .45; }
.empty-state-title { margin-top: 22rpx; color: #334155; font-size: 29rpx; font-weight: 700; }
.empty-state-desc { margin-top: 10rpx; padding: 0 30rpx; color: #7b8aa0; font-size: 23rpx; line-height: 1.6; text-align: center; }

.notice-card {
  display: flex; align-items: flex-start; margin-top: 22rpx; padding: 24rpx;
  border: 1rpx solid #dce8fb; border-radius: 22rpx; background: #f7faff;
}
.notice-icon { display: flex; align-items: center; justify-content: center; width: 42rpx; height: 42rpx; flex-shrink: 0; border-radius: 50%; background: #2563eb; color: #fff; font-size: 24rpx; font-weight: 700; }
.notice-copy { display: flex; flex-direction: column; margin-left: 16rpx; }
.notice-title { color: #274060; font-size: 25rpx; font-weight: 700; }
.notice-desc { margin-top: 5rpx; color: #6b7d93; font-size: 22rpx; line-height: 1.6; }
.bottom-placeholder { height: calc(154rpx + env(safe-area-inset-bottom, 0rpx)); }
</style>
