<template>
  <view class="profile-page">
    <view class="profile-hero">
      <view class="profile-orbit" />
      <view class="page-title-row">
        <view>
          <text class="page-kicker">ACCOUNT CENTER</text>
          <text class="page-title">个人中心</text>
        </view>
        <view class="login-state"><view class="login-state-dot" /><text>已安全登录</text></view>
      </view>

      <view class="user-card">
        <view class="avatar-wrap"><image class="avatar" src="/static/icons/default-avatar.svg" mode="aspectFit" /></view>
        <view class="user-detail">
          <text class="nickname">{{ userStore.nickname || '用户' }}</text>
          <text class="username">{{ userStore.username || '-' }}</text>
          <view class="identity-row">
            <view class="role-tag" v-if="userStore.userInfo?.roleId"><text>{{ roleLabel }}</text></view>
            <view class="scope-tag"><text>{{ userStore.userInfo?.dataScope === 'ALL' ? '全部数据' : '个人数据' }}</text></view>
          </view>
        </view>
      </view>
    </view>

    <view class="menu-section">
      <view class="section-label">账号与系统</view>
      <view class="menu-group">
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('account')">
          <view class="menu-icon-wrap menu-icon-wrap--account"><image class="menu-icon" src="/static/icons/account.svg" mode="aspectFit" /></view>
          <view class="menu-copy"><text class="menu-label">账号信息</text><text class="menu-desc">查看当前登录账号</text></view>
          <view class="menu-right"><text class="menu-value">{{ userStore.username || '-' }}</text><image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" /></view>
        </view>
        <view class="menu-divider" />
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('face')">
          <view class="menu-icon-wrap menu-icon-wrap--privacy"><image class="menu-icon" src="/static/icons/privacy.svg" mode="aspectFit" /></view>
          <view class="menu-copy"><text class="menu-label">人脸登录</text><text class="menu-desc">{{ faceStatusText }}</text></view>
          <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
        </view>
        <view class="menu-divider" />
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('homePreferences')">
          <view class="menu-icon-wrap menu-icon-wrap--account"><image class="menu-icon" src="/static/icons/home.svg" mode="aspectFit" /></view>
          <view class="menu-copy"><text class="menu-label">个性化工作台</text><text class="menu-desc">设置首页常用功能及显示顺序</text></view>
          <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
        </view>
      </view>

      <view class="section-label section-label--spaced">支持与服务</view>
      <view class="menu-group">
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('help')">
          <view class="menu-icon-wrap menu-icon-wrap--help"><image class="menu-icon" src="/static/icons/help.svg" mode="aspectFit" /></view>
          <view class="menu-copy"><text class="menu-label">使用帮助</text><text class="menu-desc">常见操作与问题说明</text></view>
          <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
        </view>
        <view class="menu-divider" />
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('about')">
          <view class="menu-icon-wrap menu-icon-wrap--about"><image class="menu-icon" src="/static/icons/about.svg" mode="aspectFit" /></view>
          <view class="menu-copy"><text class="menu-label">关于系统</text><text class="menu-desc">自行车装配 MES 移动作业端</text></view>
          <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
        </view>
        <view class="menu-divider" />
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('privacy')">
          <view class="menu-icon-wrap menu-icon-wrap--privacy"><image class="menu-icon" src="/static/icons/privacy.svg" mode="aspectFit" /></view>
          <view class="menu-copy"><text class="menu-label">隐私政策</text><text class="menu-desc">了解数据与隐私保护</text></view>
          <image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" />
        </view>
        <view class="menu-divider" />
        <view class="menu-item" hover-class="menu-item--hover" @click="onTapItem('version')">
          <view class="menu-icon-wrap menu-icon-wrap--version"><image class="menu-icon" src="/static/icons/version.svg" mode="aspectFit" /></view>
          <view class="menu-copy"><text class="menu-label">版本信息</text><text class="menu-desc">当前移动端构建版本</text></view>
          <view class="menu-right"><text class="menu-value">v1.0.0</text><image class="menu-arrow" src="/static/icons/arrow-right.svg" mode="aspectFit" /></view>
        </view>
      </view>
    </view>

    <view class="logout-section"><view class="logout-btn" hover-class="logout-btn--hover" @click="handleLogout"><text class="logout-text">退出当前账号</text></view></view>
    <view class="bottom-placeholder" />
    <TabBar />
    <FaceCapture ref="faceCapture" />
  </view>
</template>

<script setup lang="ts">
import FaceCapture from '@/components/FaceCapture.vue'
import { computed, ref } from 'vue'
import { onHide, onUnload, onShow } from '@dcloudio/uni-app'
import { useUserStore } from '@/stores/user'
import {
  appLogoutApi,
  getFaceReadinessDetailApi,
  getFaceTemplateDetailApi,
  registerFaceTemplateApi,
  revokeFaceTemplateApi,
} from '@/api/auth'
import { updateActiveTab } from '@/stores/tabBar'
import TabBar from '@/components/tab-bar/index.vue'

const userStore = useUserStore()
const faceRegistered = ref(false)
const faceReady = ref(false)
const faceCapture = ref<InstanceType<typeof FaceCapture>>()
const faceStatusText = ref('正在检查录入状态')
const faceBusy = ref(false)
let faceAttempt = 0
function cancelFaceCapture() { faceAttempt += 1; faceCapture.value?.cancel() }
onHide(cancelFaceCapture)
onUnload(cancelFaceCapture)


/** 角色标签 */
const roleLabel = computed(() => {
  const roleId = userStore.userInfo?.roleId
  if (roleId === 1) return '管理员'
  if (roleId === 2) return '操作员'
  return `角色 ${roleId}`
})

onShow(() => {
  updateActiveTab()
  if (!userStore.isLoggedIn) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  void refreshFaceStatus()
  void refreshFaceReadiness()
})

async function refreshFaceStatus(): Promise<void> {
  try {
    const [detail, readiness] = await Promise.all([getFaceTemplateDetailApi(), getFaceReadinessDetailApi()])
    faceRegistered.value = detail.registered
    const source = ({ ADMIN_UPLOAD: '管理员代录入', SELF_UPLOAD: '本人上传', SELF_CAMERA: '本人摄像头' } as Record<string, string>)[detail.enrollmentSource || ''] || '已有录入'
    faceStatusText.value = detail.cleanupStatus === 'PENDING' ? '刷脸已停用，特征清理中' : detail.cleanupStatus === 'ERROR' ? '刷脸已停用，清理重试中' : detail.cleanupStatus === 'COMPLETED' ? '已撤销，特征已清理' : !detail.registered ? '尚未录入，可上传照片或实时采集' :
      (detail.usable ? readiness.ready ? readiness.demoMode ? '演示可用 · 阈值未标定' : '可使用' : '模板已同步，登录未启用' : detail.indexStatus === 'ERROR' ? '同步失败，正在重试' : '处理中') + ' · ' + source + (detail.updatedAt ? ' · ' + detail.updatedAt.replace('T', ' ') : '')
  } catch {
    faceRegistered.value = false
  }
}

async function refreshFaceReadiness(): Promise<void> {
  try { faceReady.value = (await getFaceReadinessDetailApi()).enrollmentReady }
  catch { faceReady.value = false }
}

/** 菜单项点击 */
function onTapItem(type: string): void {
  if (type === 'homePreferences') {
    uni.navigateTo({ url: '/pages/home-preferences/index' })
    return
  }
  if (type === 'face') {
    void handleFaceSettings()
    return
  }
  const titles: Record<string, string> = {
    account: '账号信息',
    help: '使用帮助',
    about: '关于我们',
    privacy: '隐私政策',
    version: '版本信息',
  }
  uni.showToast({ title: `${titles[type] || type} — 暂未开放`, icon: 'none', duration: 1500 })
}

async function handleFaceSettings(): Promise<void> {
  if (faceBusy.value) return
  faceBusy.value = true
  try { await editFaceSettings() } finally { faceBusy.value = false }
}
async function editFaceSettings(): Promise<void> {
  if (!faceReady.value && !faceRegistered.value) {
    uni.showToast({ title: '人脸服务或加密密钥未就绪', icon: 'none', duration: 2200 })
    return
  }
  if (faceRegistered.value) {
    const action = await new Promise<number>((resolve) => {
      uni.showActionSheet({
        itemList: ['重新注册', '撤销模板'],
        success: (result) => resolve(result.tapIndex),
        fail: () => resolve(-1),
      })
    })
    if (action === 1) {
      const confirmed = await confirmRevokeFace()
      if (!confirmed) return
      try {
        await revokeFaceTemplateApi()
        faceRegistered.value = false
        await refreshFaceStatus()
        uni.showToast({ title: '刷脸登录已停用，正在清理特征', icon: 'none' })
      } catch { /* request 层统一提示 */ }
      return
    }
    if (action !== 0) return
  }

  if (!faceReady.value) { uni.showToast({ title: '录入暂不可用，请稍后重试', icon: 'none' }); return }
  const consent = await confirmFaceConsent('确认录入本人照片。保存加密识别特征和可检索向量，不保存原图；可随时撤销。重新录入将立即停用旧模板，等待新模板同步。')
  if (!consent) return
  const source = await new Promise<number>(resolve => uni.showActionSheet({
    itemList: ['上传 1～3 张照片', '摄像头实时采集'],
    success: result => resolve(result.tapIndex),
    fail: () => resolve(-1),
  }))
  if (source < 0) return
  const id = ++faceAttempt
  try {
    if (source === 0) {
      const images = await captureFaceImages()
      if (!images?.length || id !== faceAttempt) return
      await registerFaceTemplateApi({ images, consent: true })
    } else {
      const capture = await faceCapture.value?.capture()
      if (!capture || id !== faceAttempt) return
      await registerFaceTemplateApi({ frames: capture.frames, consent: true })
    }
    if (id !== faceAttempt) return
    await refreshFaceStatus()
    uni.showToast({ title: '模板已提交，向量正在同步', icon: 'success' })
  } catch { /* request 层统一提示 */ }
}

function confirmRevokeFace(): Promise<boolean> {
  return new Promise((resolve) => {
    uni.showModal({
      title: '撤销人脸模板',
      content: '撤销后将不能使用人脸登录，账号密码登录仍可使用。',
      confirmText: '确认撤销',
      cancelText: '取消',
      success: (result) => resolve(result.confirm),
      fail: () => resolve(false),
    })
  })
}

function confirmFaceConsent(content: string): Promise<boolean> {
  return new Promise((resolve) => {
    uni.showModal({
      title: '人脸信息授权',
      content,
      confirmText: '同意并继续',
      cancelText: '取消',
      success: (result) => resolve(result.confirm),
      fail: () => resolve(false),
    })
  })
}

function captureFaceImages(): Promise<string[] | null> {
  return new Promise(resolve => uni.chooseMedia({
    count: 3, mediaType: ['image'], sourceType: ['album'],
    success: async result => {
      const files = result.tempFiles?.slice(0, 3) || []
      const cleanup = () => files.forEach(file => {
        if (file.tempFilePath) uni.getFileSystemManager().unlink({ filePath: file.tempFilePath, fail: () => {} })
      })
      if (!files.length) return resolve(null)
      if (files.some(file => (file.size || 0) > 4 * 1024 * 1024)) {
        cleanup(); uni.showToast({ title: '每张照片不得超过 4 MB', icon: 'none' }); return resolve(null)
      }
      await new Promise<void>(done => uni.previewImage({
        urls: files.map(file => file.tempFilePath), complete: () => done(),
      }))
      const confirmed = await new Promise<boolean>(done => uni.showModal({
        title: '确认所选照片', content: '请确认所选照片均为本人，清晰且仅有一张人脸。',
        success: res => done(res.confirm), fail: () => done(false),
      }))
      if (!confirmed) { cleanup(); return resolve(null) }
      const values = await Promise.all(files.map(file => new Promise<string | null>(done => {
        if (!file.tempFilePath) return done(null)
        uni.getFileSystemManager().readFile({
          filePath: file.tempFilePath, encoding: 'base64',
          success: read => done(String(read.data)), fail: () => done(null),
        })
      })))
      cleanup()
      resolve(values.length && values.every(Boolean) ? values as string[] : null)
    },
    fail: () => resolve(null),
  }))
}

/** 退出登录 */
async function handleLogout(): Promise<void> {
  const confirmed = await new Promise<boolean>((resolve) => {
    uni.showModal({
      title: '退出登录',
      content: '确定要退出当前账号吗？',
      confirmText: '退出登录',
      cancelText: '取消',
      confirmColor: '#F53F3F',
      success: (res) => { resolve(res.confirm) },
      fail: () => { resolve(false) },
    })
  })
  if (!confirmed) return

  // 先尝试调用服务端退出接口撤销 Refresh Token
  try {
    await appLogoutApi()
  } catch {
    // 服务端调用失败不影响本地退出
  }

  // 清理本地所有认证数据
  userStore.logout()
  uni.reLaunch({ url: '/pages/login/index' })
}
</script>

<style scoped>
.face-camera-overlay { position: fixed; z-index: 1000; inset: 0; display: flex; flex-direction: column; background: #101820; }
.face-camera { width: 100%; height: 100%; }
.camera-challenge-panel { position: absolute; right: 28rpx; bottom: calc(env(safe-area-inset-bottom) + 40rpx); left: 28rpx; display: flex; flex-direction: column; align-items: center; padding: 28rpx; background: rgba(12,24,39,.88); }
.camera-challenge-title, .camera-challenge-step { color: #fff; }
.camera-challenge-title { font-size: 28rpx; font-weight: 700; }
.camera-challenge-step { margin-top: 14rpx; font-size: 26rpx; }
.camera-cancel-btn { margin-top: 12rpx; color: #fff; background: transparent; }
.profile-page { min-height: 100vh; background: #f3f6fb; padding-bottom: env(safe-area-inset-bottom); }
.profile-hero { position: relative; padding: calc(env(safe-area-inset-top, 0rpx) + 26rpx) 28rpx 48rpx; overflow: hidden; background: linear-gradient(145deg, #0f2747 0%, #173d70 65%, #1d4f91 100%); }
.profile-orbit { position: absolute; width: 330rpx; height: 330rpx; top: -180rpx; right: -100rpx; border: 1rpx solid rgba(255,255,255,.1); border-radius: 50%; }
.page-title-row { position: relative; z-index: 2; display: flex; align-items: flex-end; justify-content: space-between; }
.page-title-row > view:first-child { display: flex; flex-direction: column; }
.page-kicker { color: rgba(255,255,255,.45); font-size: 18rpx; letter-spacing: 3rpx; }
.page-title { margin-top: 5rpx; color: #fff; font-size: 36rpx; font-weight: 700; }
.login-state { display: flex; align-items: center; padding: 7rpx 14rpx; border-radius: 999rpx; background: rgba(15,23,42,.2); color: rgba(255,255,255,.72); font-size: 20rpx; }
.login-state-dot { width: 9rpx; height: 9rpx; margin-right: 8rpx; border-radius: 50%; background: #4ade80; }
.user-card { position: relative; z-index: 2; display: flex; align-items: center; margin-top: 30rpx; padding: 28rpx; border: 1rpx solid rgba(255,255,255,.14); border-radius: 28rpx; background: rgba(255,255,255,.1); backdrop-filter: blur(12rpx); }
.avatar-wrap { display: flex; align-items: center; justify-content: center; width: 114rpx; height: 114rpx; flex-shrink: 0; border: 1rpx solid rgba(255,255,255,.2); border-radius: 28rpx; background: rgba(255,255,255,.1); }
.avatar { width: 88rpx; height: 88rpx; }
.user-detail { display: flex; min-width: 0; flex: 1; flex-direction: column; margin-left: 22rpx; }
.nickname { overflow: hidden; color: #fff; font-size: 36rpx; font-weight: 700; text-overflow: ellipsis; white-space: nowrap; }
.username { margin-top: 5rpx; color: rgba(255,255,255,.58); font-size: 23rpx; }
.identity-row { display: flex; align-items: center; margin-top: 14rpx; }
.role-tag, .scope-tag { display: inline-flex; padding: 6rpx 14rpx; border-radius: 999rpx; background: rgba(255,255,255,.12); color: rgba(255,255,255,.82); font-size: 20rpx; }
.scope-tag { margin-left: 10rpx; }
.menu-section { padding: 28rpx 28rpx 0; }
.section-label { margin: 0 4rpx 14rpx; color: #64748b; font-size: 23rpx; font-weight: 600; }
.section-label--spaced { margin-top: 26rpx; }
.menu-group { overflow: hidden; border: 1rpx solid #e5ebf3; border-radius: 24rpx; background: #fff; box-shadow: 0 8rpx 26rpx rgba(30,64,175,.045); }
.menu-item { display: flex; align-items: center; min-height: 112rpx; padding: 22rpx 22rpx; transition: background .15s ease; }
.menu-item--hover { background: #f7f9fc; }
.menu-divider { height: 1rpx; margin-left: 88rpx; background: #edf1f6; }
.menu-icon-wrap { display: flex; align-items: center; justify-content: center; width: 52rpx; height: 52rpx; flex-shrink: 0; margin-right: 18rpx; border-radius: 15rpx; }
.menu-icon-wrap--account { background: #eaf1ff; } .menu-icon-wrap--help { background: #eaf8ef; } .menu-icon-wrap--about { background: #eaf7fd; } .menu-icon-wrap--privacy { background: #f4efff; } .menu-icon-wrap--version { background: #eef2f7; }
.menu-icon { width: 30rpx; height: 30rpx; }
.menu-copy { display: flex; min-width: 0; flex: 1; flex-direction: column; }
.menu-label { color: #172033; font-size: 28rpx; font-weight: 600; }
.menu-desc { margin-top: 5rpx; overflow: hidden; color: #8a98aa; font-size: 21rpx; text-overflow: ellipsis; white-space: nowrap; }
.menu-right { display: flex; align-items: center; max-width: 210rpx; }
.menu-value { margin-right: 7rpx; overflow: hidden; color: #7b8aa0; font-size: 23rpx; text-overflow: ellipsis; white-space: nowrap; }
.menu-arrow { width: 28rpx; height: 28rpx; flex-shrink: 0; opacity: .38; }
.logout-section { padding: 32rpx 28rpx 0; }
.logout-btn { display: flex; width: 100%; height: 92rpx; align-items: center; justify-content: center; border: 1rpx solid #f4d5d5; border-radius: 20rpx; background: #fff; }
.logout-btn--hover { background: #fff6f6; }
.logout-text { color: #ef4444; font-size: 27rpx; font-weight: 600; }
.bottom-placeholder { height: calc(154rpx + env(safe-area-inset-bottom, 0rpx)); }
</style>
