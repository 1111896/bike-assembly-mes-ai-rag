<template>
  <main class="login-page">
    <section class="login-visual">
      <div class="login-brand">
        <span class="login-brand-mark">🚲</span>
        <div>
          <strong>自行车装配 MES</strong>
          <small>MANUFACTURING EXECUTION SYSTEM</small>
        </div>
      </div>

      <div class="login-visual-copy">
        <span class="visual-kicker">SMART MANUFACTURING</span>
        <h1>让生产现场更透明，<br />让装配过程更高效。</h1>
        <p>覆盖基础数据、生产执行、仓储、质量与报表分析的一体化制造管理平台。</p>

        <div class="feature-list">
          <div class="feature-item">
            <span><el-icon><DataAnalysis /></el-icon></span>
            <div><strong>生产可视</strong><small>关键业务数据集中呈现</small></div>
          </div>
          <div class="feature-item">
            <span><el-icon><Connection /></el-icon></span>
            <div><strong>流程协同</strong><small>贯通工单、设备与仓储环节</small></div>
          </div>
          <div class="feature-item">
            <span><el-icon><CircleCheck /></el-icon></span>
            <div><strong>质量闭环</strong><small>持续追踪生产与质量状态</small></div>
          </div>
        </div>
      </div>

      <div class="login-visual-footer">MES PLATFORM · V3.2</div>
    </section>

    <section class="login-panel">
      <div class="login-card">
        <div class="mobile-brand">
          <span>🚲</span>
          <strong>自行车装配 MES</strong>
        </div>

        <span class="login-kicker">WELCOME BACK</span>
        <h2>登录管理控制台</h2>
        <p class="login-description">使用账号密码或已注册的人脸模板登录。</p>

        <el-radio-group v-model="authMode" class="auth-modes" size="default">
          <el-radio-button value="password">密码</el-radio-button>
          <el-radio-button value="account-face">账号 + 人脸</el-radio-button>
          <el-radio-button value="face">纯人脸</el-radio-button>
        </el-radio-group>
        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          size="large"
          @submit.prevent="handleLogin"
        >
          <el-form-item v-if="authMode !== 'face'" label="用户名" prop="username">
            <el-input v-model="form.username" placeholder="请输入用户名" prefix-icon="User" />
          </el-form-item>
          <el-form-item v-if="authMode === 'password'" label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              prefix-icon="Lock"
              show-password
            />
          </el-form-item>
          <div v-if="authMode !== 'password'" class="face-capture">
            <el-select
              v-if="cameraActive && cameraDevices.length > 1"
              v-model="selectedCameraId"
              class="camera-select"
              size="small"
              aria-label="选择摄像头"
              @change="switchCamera"
            >
              <el-option
                v-for="(device, index) in cameraDevices"
                :key="device.deviceId"
                :label="device.label || `摄像头 ${index + 1}`"
                :value="device.deviceId"
              />
            </el-select>
            <video v-if="cameraActive" ref="videoRef" autoplay muted playsinline disablepictureinpicture />
            <small v-if="cameraActive && activeCameraName">
              {{ activeCameraName }}<span v-if="videoResolution"> · {{ videoResolution }}</span>
            </small>
            <el-button v-if="!cameraActive" :disabled="loading" @click="startCamera">
              <el-icon><Camera /></el-icon>
              开启摄像头
            </el-button>
            <el-button v-else type="primary" :loading="loading" @click="captureAndLogin">
              <el-icon><Camera /></el-icon>
              拍摄并登录
            </el-button>
            <small>采集照片仅用于本次识别，不会保存在业务服务器。</small>
          </div>
          <el-form-item class="login-submit-item">
            <el-button v-if="authMode === 'password'" type="primary" native-type="submit" :loading="loading">
              登录系统
              <el-icon class="login-button-icon"><Right /></el-icon>
            </el-button>
          </el-form-item>
        </el-form>

        <div class="security-note">
          <el-icon><Lock /></el-icon>
          <span>人脸识别不可用时，可继续使用账号密码登录</span>
        </div>
      </div>
    </section>
  </main>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Camera } from '@element-plus/icons-vue'
import axios from 'axios'
import { useUserStore } from '@/stores/user'
import { usePermissionStore } from '@/stores/permission'
import { getCameraAccessErrorMessage } from '@/utils/cameraAccess'

const route = useRoute()
const router = useRouter()
const formRef = ref<FormInstance>()
const loading = ref(false)
const authMode = ref<'password' | 'account-face' | 'face'>('password')
const videoRef = ref<HTMLVideoElement>()
const cameraActive = ref(false)
const cameraDevices = ref<MediaDeviceInfo[]>([])
const selectedCameraId = ref('')
let cameraStream: MediaStream | null = null
const activeCameraName = computed(() =>
  cameraDevices.value.find(device => device.deviceId === selectedCameraId.value)?.label || '默认摄像头'
)
const videoResolution = computed(() => {
  const video = videoRef.value
  return video?.videoWidth && video.videoHeight ? `${video.videoWidth} × ${video.videoHeight}` : ''
})

// 与项目种子数据中的演示账号保持一致。
const form = reactive({ username: 'admin', password: 'Demo@123456' })

const rules = computed<FormRules>(() => ({
  username: [{ required: authMode.value !== 'face', message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: authMode.value === 'password', message: '请输入密码', trigger: 'blur' }]
}))

/**
 * 登录并保存双 Token、用户信息及权限状态。
 */
async function handleLogin() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true

  try {
    const res = await axios.post('/admin/user/login', form)
    if (res.data?.code === 1) {
      await completeLogin(res.data.data)
    } else {
      ElMessage.error(res.data?.msg || '登录失败')
    }
  } catch (e: any) {
    const message = e.response?.data?.msg
      || (e.code === 'ERR_NETWORK' ? '无法连接 MES 服务，请确认后端已启动。' : '登录失败，请检查账号密码后重试。')
    ElMessage.error(message)
  } finally {
    loading.value = false
  }
}

async function startCamera(deviceId?: string) {
  try {
    if (!window.isSecureContext) {
      throw new Error('insecure-context')
    }
    if (!navigator.mediaDevices?.getUserMedia) {
      throw new Error('camera-api-unavailable')
    }
    const videoConstraint: MediaTrackConstraints = deviceId
      ? { deviceId: { exact: deviceId } }
      : { facingMode: { ideal: 'user' } }
    try {
      cameraStream = await navigator.mediaDevices.getUserMedia({
        video: videoConstraint,
        audio: false
      })
    } catch (error: any) {
      if (!['OverconstrainedError', 'NotFoundError'].includes(error?.name)) throw error
      cameraStream = await navigator.mediaDevices.getUserMedia({ video: true, audio: false })
    }
    const videoTrack = cameraStream.getVideoTracks()[0]
    const settings = videoTrack?.getSettings()
    cameraDevices.value = (await navigator.mediaDevices.enumerateDevices())
      .filter(device => device.kind === 'videoinput')
    selectedCameraId.value = settings?.deviceId || cameraDevices.value[0]?.deviceId || ''
    cameraActive.value = true
    await nextTick()
    const video = videoRef.value
    if (!video) throw new Error('camera-video-unavailable')
    const frameReady = waitForCameraFrame(video)
    video.srcObject = cameraStream
    await Promise.all([video.play(), frameReady])
  } catch (error: any) {
    stopCamera()
    selectedCameraId.value = ''
    const cameraError = error?.message === 'insecure-context'
      ? { name: 'SecurityError' }
      : error?.message === 'camera-api-unavailable'
        ? { name: window.isSecureContext ? 'NotSupportedError' : 'SecurityError' }
        : error?.message === 'camera-frame-timeout' || error?.message === 'camera-video-unavailable'
          ? { name: 'CameraFrameError' }
        : error
    ElMessage.error(getCameraAccessErrorMessage(cameraError, window.isSecureContext))
  }
}

async function switchCamera(deviceId: string) {
  if (!deviceId || deviceId === cameraStream?.getVideoTracks()[0]?.getSettings().deviceId) return
  stopCamera()
  await startCamera(deviceId)
}

function waitForCameraFrame(video: HTMLVideoElement): Promise<void> {
  if (video.readyState >= HTMLMediaElement.HAVE_CURRENT_DATA && video.videoWidth > 0) {
    return Promise.resolve()
  }

  return new Promise((resolve, reject) => {
    const timeout = window.setTimeout(() => finish(new Error('camera-frame-timeout')), 8000)
    const onLoadedData = () => {
      if (video.videoWidth > 0) finish()
    }
    const onError = () => finish(new Error('camera-video-unavailable'))
    const finish = (error?: Error) => {
      window.clearTimeout(timeout)
      video.removeEventListener('loadeddata', onLoadedData)
      video.removeEventListener('error', onError)
      if (error) reject(error)
      else resolve()
    }

    video.addEventListener('loadeddata', onLoadedData)
    video.addEventListener('error', onError)
  })
}

async function captureAndLogin() {
  if (!videoRef.value || !cameraActive.value) return
  if (authMode.value === 'account-face' && !form.username.trim()) {
    ElMessage.warning('请输入用户名')
    return
  }
  const video = videoRef.value
  if (!video.videoWidth || !video.videoHeight) {
    ElMessage.warning('摄像头画面尚未就绪')
    return
  }
  const canvas = document.createElement('canvas')
  canvas.width = video.videoWidth
  canvas.height = video.videoHeight
  canvas.getContext('2d')?.drawImage(video, 0, 0)
  const imageBase64 = canvas.toDataURL('image/jpeg', 0.85).split(',')[1]
  loading.value = true
  stopCamera()
  try {
    const res = await axios.post('/admin/user/face-login', {
      username: authMode.value === 'face' ? undefined : form.username.trim(),
      imageBase64
    })
    if (res.data?.code === 1) await completeLogin(res.data.data)
    else ElMessage.error(res.data?.msg || '人脸登录失败')
  } catch (error: any) {
    const message = error.response?.data?.msg
      || (error.code === 'ERR_NETWORK' ? '无法连接 MES 服务，请确认后端已启动。' : '人脸登录失败')
    ElMessage.error(message)
  } finally {
    loading.value = false
  }
}

async function completeLogin(u: any) {
  const userStore = useUserStore()
  const permissionStore = usePermissionStore()
  if (u.accessToken) localStorage.setItem('token', u.accessToken)
  if (u.refreshToken) localStorage.setItem('refreshToken', u.refreshToken)
  userStore.login({
    id: u.id,
    username: u.username,
    nickname: u.nickname,
    roleId: u.roleId,
    token: u.accessToken || u.token,
    permissions: u.permissions || [],
    dataScope: u.dataScope || 'SELF',
    mustChangePassword: u.mustChangePassword,
    passwordExpired: u.passwordExpired
  })
  permissionStore.resetPermission()
  ElMessage.success('登录成功')
  if (u.mustChangePassword === 1 || u.passwordExpired === true) {
    await router.replace({ path: '/change-password', query: { forced: '1' } })
    return
  }
  await router.replace((route.query.redirect as string) || '/')
}

function stopCamera() {
  cameraStream?.getTracks().forEach(track => track.stop())
  cameraStream = null
  cameraActive.value = false
}

onBeforeUnmount(stopCamera)
</script>

<style scoped lang="scss">
.login-page {
  display: grid;
  min-height: 100vh;
  grid-template-columns: minmax(480px, 1.08fr) minmax(460px, 0.92fr);
  overflow: hidden;
  background: #f6f8fb;
}

.login-visual {
  position: relative;
  display: flex;
  min-height: 100vh;
  padding: 40px clamp(42px, 5vw, 82px);
  overflow: hidden;
  flex-direction: column;
  color: #fff;
  background:
    radial-gradient(circle at 78% 18%, rgb(59 130 246 / 30%), transparent 28%),
    radial-gradient(circle at 16% 82%, rgb(14 165 233 / 15%), transparent 26%),
    linear-gradient(145deg, #13243a 0%, #17345a 56%, #174b78 100%);
}

.login-visual::before {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgb(255 255 255 / 4%) 1px, transparent 1px),
    linear-gradient(90deg, rgb(255 255 255 / 4%) 1px, transparent 1px);
  background-size: 42px 42px;
  mask-image: linear-gradient(135deg, #000, transparent 84%);
  content: '';
}

.login-visual::after {
  position: absolute;
  right: -190px;
  bottom: -220px;
  width: 520px;
  height: 520px;
  border: 80px solid rgb(96 165 250 / 8%);
  border-radius: 50%;
  content: '';
}

.login-brand,
.login-visual-copy,
.login-visual-footer {
  position: relative;
  z-index: 2;
}

.login-brand {
  display: flex;
  align-items: center;
}

.login-brand-mark {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  font-size: 23px;
  background: rgb(255 255 255 / 10%);
  border: 1px solid rgb(255 255 255 / 15%);
  border-radius: 13px;
  backdrop-filter: blur(10px);
}

.login-brand > div {
  display: flex;
  margin-left: 13px;
  flex-direction: column;

  strong {
    color: #f8fbff;
    font-size: 16px;
    font-weight: 700;
  }

  small {
    margin-top: 4px;
    color: #849bb6;
    font-size: 9px;
    letter-spacing: 1.15px;
  }
}

.login-visual-copy {
  width: min(620px, 100%);
  margin: auto 0;
  padding: 70px 0;
}

.visual-kicker,
.login-kicker {
  color: #7cc4ff;
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 2px;
}

.login-visual-copy h1 {
  margin: 18px 0 20px;
  color: #fff;
  font-size: clamp(38px, 4.2vw, 60px);
  font-weight: 700;
  line-height: 1.25;
  letter-spacing: -1px;
}

.login-visual-copy > p {
  max-width: 550px;
  color: #aabdd2;
  font-size: 15px;
  line-height: 1.9;
}

.feature-list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 13px;
  margin-top: 38px;
}

.feature-item {
  display: flex;
  min-width: 0;
  padding: 15px;
  background: rgb(255 255 255 / 5%);
  border: 1px solid rgb(255 255 255 / 8%);
  border-radius: 12px;
  backdrop-filter: blur(10px);
}

.feature-item > span {
  display: inline-flex;
  flex: 0 0 34px;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  color: #93c5fd;
  font-size: 16px;
  background: rgb(59 130 246 / 14%);
  border-radius: 9px;
}

.feature-item > div {
  display: flex;
  min-width: 0;
  margin-left: 10px;
  flex-direction: column;

  strong {
    color: #edf5ff;
    font-size: 12px;
    font-weight: 600;
  }

  small {
    margin-top: 4px;
    color: #8195ad;
    font-size: 9px;
    line-height: 1.45;
  }
}

.login-visual-footer {
  color: #7188a4;
  font-size: 9px;
  letter-spacing: 1.6px;
}

.login-panel {
  display: flex;
  min-height: 100vh;
  align-items: center;
  justify-content: center;
  padding: 48px;
  background:
    radial-gradient(circle at 86% 12%, rgb(37 99 235 / 7%), transparent 25%),
    #f7f9fc;
}

.login-card {
  width: min(420px, 100%);
  padding: 42px;
  background: #fff;
  border: 1px solid #e7ecf3;
  border-radius: 18px;
  box-shadow: 0 24px 70px rgb(27 46 78 / 12%);
}

.mobile-brand {
  display: none;
}

.login-kicker {
  color: var(--mes-primary);
}

.login-card h2 {
  margin: 10px 0 8px;
  color: var(--mes-text-primary);
  font-size: 26px;
  font-weight: 750;
  letter-spacing: -0.3px;
}

.login-description {
  margin-bottom: 28px;
  color: var(--mes-text-muted);
  font-size: 13px;
  line-height: 1.7;
}

.auth-modes {
  display: flex;
  width: 100%;
  margin: 0 0 22px;
}

.auth-modes :deep(.el-radio-button) {
  flex: 1;
}

.auth-modes :deep(.el-radio-button__inner) {
  width: 100%;
  padding-inline: 8px;
}

.face-capture {
  display: grid;
  justify-items: start;
  gap: 10px;
  margin: 0 0 18px;
}

.face-capture video {
  width: 100%;
  max-height: 250px;
  aspect-ratio: 4 / 3;
  object-fit: cover;
  transform: scaleX(-1);
  background: #101820;
  border-radius: 6px;
}

.camera-select {
  width: 100%;
}

.face-capture small {
  color: var(--mes-text-muted);
  font-size: 11px;
  line-height: 1.5;
}

:deep(.el-form-item__label) {
  padding-bottom: 7px;
  color: var(--mes-text-secondary);
  font-size: 12px;
  font-weight: 600;
}

:deep(.el-input__wrapper) {
  min-height: 46px;
  padding: 0 14px;
  background: #f8fafc;
  border-radius: 10px;
  box-shadow: 0 0 0 1px #e5eaf1 inset;
}

:deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #cbd7e6 inset;
}

:deep(.el-input__wrapper.is-focus) {
  background: #fff;
  box-shadow: 0 0 0 1px var(--mes-primary) inset, 0 0 0 4px rgb(37 99 235 / 8%);
}

.login-submit-item {
  margin-top: 8px;
  margin-bottom: 0;
}

.login-submit-item :deep(.el-form-item__content),
.login-submit-item :deep(.el-button) {
  width: 100%;
}

.login-submit-item :deep(.el-button) {
  min-height: 46px;
  font-weight: 600;
  border-radius: 10px;
  box-shadow: 0 8px 20px rgb(37 99 235 / 22%);
}

.login-button-icon {
  margin-left: 7px;
}

.security-note {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 7px;
  margin-top: 24px;
  color: var(--mes-text-placeholder);
  font-size: 10px;
}

@media (max-width: 1100px) {
  .login-page {
    grid-template-columns: minmax(400px, 0.9fr) minmax(430px, 1.1fr);
  }

  .feature-list {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 820px) {
  .login-page {
    display: block;
  }

  .login-visual {
    display: none;
  }

  .login-panel {
    min-height: 100vh;
    padding: 24px;
  }

  .mobile-brand {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 30px;
    color: var(--mes-text-primary);
    font-size: 14px;
  }

  .mobile-brand span {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 36px;
    height: 36px;
    background: var(--mes-primary-soft);
    border-radius: 10px;
  }
}

@media (max-width: 480px) {
  .login-panel {
    padding: 16px;
  }

  .login-card {
    padding: 30px 24px;
    border-radius: 15px;
  }
}
</style>
