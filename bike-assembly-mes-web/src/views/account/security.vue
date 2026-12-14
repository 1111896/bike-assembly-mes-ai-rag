<template>
  <PageContainer title="人脸隐私中心" description="由你管理人脸授权、识别模板与操作记录。">
    <section class="security-content">
      <div class="status-row">
        <div>
          <h2>人脸登录</h2>
          <p>{{ presentation.description }}</p>
        </div>
        <el-tag :type="presentation.type">{{ presentation.label }}</el-tag>
      </div>

      <div class="privacy-facts">
        <span>原始照片不持久化</span><span>本人授权后录入</span><span>随时撤销刷脸</span>
      </div>

      <div class="camera-area" :style="{ aspectRatio: previewAspect }">
        <video v-if="cameraActive" ref="videoRef" autoplay muted playsinline />
        <div v-else class="camera-placeholder">
          <el-icon><Camera /></el-icon>
          <span>摄像头未开启</span>
        </div>
        <FaceDetectionOverlay v-if="cameraActive" :detection="detection" />
      </div>
      <FaceScanProgress v-if="cameraActive || scanPhase !== 'idle'" :phase="scanPhase" :captured="captured" :message="scanMessage" />

      <el-checkbox v-model="consent" :disabled="busy">
        我同意处理本人人脸信息，了解系统保存加密特征和可检索向量，不保存原始照片；我可以随时撤销。
      </el-checkbox>
      <input ref="fileInput" hidden type="file" accept="image/jpeg,image/png,image/webp" multiple @change="handleFiles" />
      <div class="selected-files" v-if="images.length">
        <figure v-for="(image, index) in images" :key="index"><img :src="image.preview" :alt="image.name" /><figcaption>{{ image.name }}</figcaption></figure>
      </div>
      <p v-if="cameraActive" class="notice">{{ cameraNotice }}</p>
      <p class="notice">{{ enrollmentReady ? '可上传 1～3 张本人照片，或开启摄像头录入。' : '录入暂不可用，请稍后重试或联系管理员。' }}</p>
      <el-alert v-if="registered && templateDetail?.usable && !ready && readinessChecked" class="login-readiness-alert" type="warning" :closable="false" show-icon :title="readiness?.reason || '人脸模板已录入，但刷脸登录服务尚未就绪。'" />
      <el-alert v-if="registered && templateDetail?.usable && ready && readiness?.demoMode" class="login-readiness-alert" type="warning" :closable="false" show-icon title="课程演示模式：阈值未标定。" />
      <p v-if="templateDetail?.updatedAt" class="notice">来源：{{ sourceText }} · 更新时间：{{ templateDetail.updatedAt.replace('T', ' ') }}</p>
      <p v-if="templateDetail?.consentedAt" class="notice">最近授权时间：{{ templateDetail.consentedAt.replace('T', ' ') }}</p>
      <div class="actions">
        <el-button v-if="!cameraActive" :disabled="busy || !enrollmentReady || !consent || cameraStarting" @click="startCamera">
          <el-icon><Camera /></el-icon>
          开启摄像头
        </el-button>
        <el-button v-if="!cameraActive" :disabled="busy || !enrollmentReady" @click="fileInput?.click()">
          上传本人照片
        </el-button>
        <el-button v-if="cameraActive || cameraStarting" @click="stopCamera">取消采集</el-button>
        <el-button v-if="cameraActive" type="primary" :loading="busy" :disabled="!consent || !detection?.quality" @click="register">
          <el-icon><Camera /></el-icon>
          {{ registered ? '重新注册' : '注册人脸模板' }}
        </el-button>
        <el-button v-if="images.length" type="primary" :loading="busy" :disabled="!consent" @click="register">确认保存所选照片</el-button>
        <el-button v-if="registered" type="danger" plain :disabled="busy" @click="revoke">
          撤销人脸登录
        </el-button>
      </div>
      <p class="notice">重新录入会立即停用旧模板，待新模板同步后恢复。撤销会立即停止刷脸登录并清理特征；账号密码仍可使用。摄像头使用三帧被动活体校验。</p>
      <FaceEventTimeline :events="events" :loading="eventsLoading" :error="eventsError" />
    </section>
  </PageContainer>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Camera } from '@element-plus/icons-vue'
import PageContainer from '@/components/PageContainer.vue'
import FaceDetectionOverlay from '@/components/FaceDetectionOverlay.vue'
import FaceScanProgress from '@/components/FaceScanProgress.vue'
import FaceEventTimeline from '@/components/FaceEventTimeline.vue'
import { facePresentation, faceRequestError } from '@/utils/facePresentation'
import { getCameraAccessErrorMessage } from '@/utils/cameraAccess'
import { detectFace, getFaceReadiness, getFaceTemplateDetail, getFaceEvents, registerFaceTemplate, revokeFaceTemplate, type FaceDetection, type FaceReadiness, type FaceTemplateDetail, type FaceEvent } from '@/api/face'

const templateDetail = ref<FaceTemplateDetail | null>(null)
const registered = computed(() => Boolean(templateDetail.value?.registered))
const presentation = computed(() => facePresentation(templateDetail.value, readiness.value))
const events = ref<FaceEvent[]>([])
const eventsLoading = ref(true)
const eventsError = ref('')
const previewAspect = ref('4 / 3')
const scanPhase = ref<'idle' | 'prepare' | 'detect' | 'capture' | 'verify' | 'success' | 'error'>('idle')
const captured = ref(0)
const scanMessage = ref('')
const fileInput = ref<HTMLInputElement>()
const images = ref<{ name: string; imageBase64: string; preview: string }[]>([])
const detection = ref<FaceDetection | null>(null)
const ready = computed(() => Boolean(readiness.value?.ready))
const readinessChecked = ref(false)
const readiness = ref<FaceReadiness | null>(null)
const enrollmentReady = computed(() => Boolean(readiness.value?.enrollmentReady))
const sourceText = computed(() => ({ ADMIN_UPLOAD: '管理员代录入', SELF_UPLOAD: '本人上传', SELF_CAMERA: '本人摄像头' } as Record<string, string>)[templateDetail.value?.enrollmentSource || ''] || '已有录入')
const consent = ref(false)
const busy = ref(false)
const cameraActive = ref(false)
const cameraStarting = ref(false)
const cameraNotice = ref('正在检测画面')
const videoRef = ref<HTMLVideoElement>()
let stream: MediaStream | null = null
let checkingDetection = false
let timer = 0
let polling = 0
let generation = 0
let mounted = true
let registerAbort: AbortController | null = null
let goodPreviews = 0

async function refreshEvents() {
  try {
    const result = await getFaceEvents()
    if (mounted) { events.value = result; eventsError.value = '' }
  } catch { if (mounted) eventsError.value = '记录暂时无法读取，请稍后刷新。' }
  finally { if (mounted) eventsLoading.value = false }
}

async function refreshReadiness() {
  const result = await getFaceReadiness().catch(() => null)
  if (mounted) { readiness.value = result; readinessChecked.value = true }
}

async function refreshStatus() {
  const id = generation
  try {
    const detail = await getFaceTemplateDetail()
    if (mounted && id === generation) templateDetail.value = detail
  } catch { /* Existing API layer reports failures. */ }
}
onMounted(async () => {
  document.addEventListener('visibilitychange', onVisibility)
  await Promise.all([refreshStatus(), refreshReadiness(), refreshEvents()])
  if (!mounted) return
  polling = window.setInterval(() => {
    if (!document.hidden) {
      void refreshReadiness()
      if (['PENDING', 'ERROR'].includes(templateDetail.value?.indexStatus || '') || ['PENDING', 'ERROR'].includes(templateDetail.value?.cleanupStatus || '')) {
        void Promise.all([refreshStatus(), refreshEvents()])
      }
    }
  }, 5000)
})
onBeforeUnmount(() => {
  mounted = false; stopCamera(); images.value = []
  window.clearInterval(polling)
  document.removeEventListener('visibilitychange', onVisibility)
})
function onVisibility() {
  if (document.hidden) stopCamera()
  else void Promise.all([refreshStatus(), refreshReadiness(), refreshEvents()])
}
async function startCamera() {
  if (!consent.value || busy.value || cameraStarting.value) return
  stopCamera()
  const id = generation
  cameraStarting.value = true
  scanPhase.value = 'prepare'; captured.value = 0; scanMessage.value = ''
  try {
    if (!navigator.mediaDevices?.getUserMedia) throw new Error('请使用 HTTPS 或本机浏览器访问摄像头')
    const acquired = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' }, audio: false })
    if (!mounted || id !== generation) { acquired.getTracks().forEach(track => track.stop()); return }
    stream = acquired; images.value = []; cameraActive.value = true
    await nextTick()
    if (!videoRef.value || id !== generation) return
    videoRef.value.srcObject = stream
    await videoRef.value.play()
    if (!mounted || id !== generation) return
    previewAspect.value = `${videoRef.value.videoWidth || 4} / ${videoRef.value.videoHeight || 3}`
    scanPhase.value = 'detect'
    timer = window.setInterval(() => { void runDetection(id) }, 1050)
  } catch (error: any) {
    if (id === generation) { stopCamera(); scanPhase.value = 'error'; scanMessage.value = getCameraAccessErrorMessage(error, window.isSecureContext); ElMessage.error(scanMessage.value) }
  } finally { if (id === generation) cameraStarting.value = false }
}
function frame(preview = false) {
  const video = videoRef.value
  if (!video?.videoWidth || !video.videoHeight) throw new Error('相机画面尚未就绪')
  const canvas = document.createElement('canvas')
  canvas.width = preview ? Math.min(640, video.videoWidth) : Math.min(1280, video.videoWidth)
  canvas.height = Math.round(canvas.width * video.videoHeight / video.videoWidth)
  canvas.getContext('2d')?.drawImage(video, 0, 0, canvas.width, canvas.height)
  return canvas.toDataURL('image/jpeg', preview ? .65 : .85).split(',')[1]
}
async function runDetection(id: number) {
  if (!cameraActive.value || busy.value || checkingDetection) return
  checkingDetection = true
  try {
    const result = await detectFace(frame(true))
    if (id === generation) {
      detection.value = result; cameraNotice.value = result.message
      goodPreviews = result.quality ? goodPreviews + 1 : 0
      if (goodPreviews >= 2 && consent.value) void register()
    }
  } catch { if (id === generation) { detection.value = null; goodPreviews = 0; cameraNotice.value = '实时检测暂不可用，请重试' } }
  finally { checkingDetection = false }
}
async function handleFiles(event: Event) {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files || []); input.value = ''
  if (!files.length) return
  if (files.length > 3) return ElMessage.warning('请选择 1～3 张照片')
  if (files.some(file => !['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 4 * 1024 * 1024)) return ElMessage.warning('每张 JPG、PNG 或 WEBP 图片不得超过 4 MB')
  stopCamera()
  const id = generation
  try {
    const result = await Promise.all(files.map(file => new Promise<{ name: string; imageBase64: string; preview: string }>((resolve, reject) => {
      const reader = new FileReader()
      reader.onload = () => resolve({ name: file.name, imageBase64: String(reader.result).split(',')[1], preview: String(reader.result) })
      reader.onerror = () => reject(new Error('无法读取照片')); reader.readAsDataURL(file)
    })))
    if (id === generation && mounted) { images.value = result; scanPhase.value = 'idle' }
  } catch { ElMessage.error('读取照片失败，请重试') }
}
async function register() {
  if (busy.value || !consent.value) return
  const id = generation
  busy.value = true
  if (registered.value) {
    try { await ElMessageBox.confirm('保存后旧模板立即停用，新模板同步完成后恢复刷脸登录。', '确认重新录入') }
    catch { if (id === generation) stopCamera(); return }
  }
  if (id !== generation || !mounted) return
  if (!consent.value) { busy.value = false; return }
  registerAbort = new AbortController()
  try {
    let data: { images?: string[]; frames?: string[]; consent: boolean }
    if (cameraActive.value) {
      if (!detection.value?.quality) throw new Error('请等待画面检测合格')
      scanPhase.value = 'capture'; captured.value = 0; scanMessage.value = ''
      const frames: string[] = []
      for (let i = 0; i < 3; i += 1) {
        if (i) await new Promise(resolve => setTimeout(resolve, 350))
        if (id !== generation || !cameraActive.value) return
        frames.push(frame())
        captured.value = frames.length
      }
      data = { frames, consent: true }
    } else {
      if (!images.value.length) return
      data = { images: images.value.map(image => image.imageBase64), consent: true }
    }
    if (id !== generation || !mounted) return
    releaseCamera()
    scanPhase.value = 'verify'; scanMessage.value = '相机已关闭，正在校验并保存识别模板…'
    await registerFaceTemplate(data, registerAbort.signal)
    if (id !== generation || !mounted) return
    images.value = []; consent.value = false
    await Promise.all([refreshStatus(), refreshEvents()])
    if (id !== generation || !mounted) return
    scanPhase.value = 'success'; scanMessage.value = '模板已保存，检索向量正在同步；同步完成并开放登录后即可刷脸。'
    ElMessage.success('模板已提交，正在同步')
  } catch (error: any) {
    if (id === generation && mounted) { scanPhase.value = 'error'; scanMessage.value = faceRequestError(error); ElMessage.warning(scanMessage.value); void refreshEvents() }
  }
  finally { if (id === generation) { releaseCamera(); busy.value = false; registerAbort = null } }
}
async function revoke() {
  if (busy.value) return
  const id = generation
  busy.value = true
  try { await ElMessageBox.confirm('撤销后停止刷脸登录，仍可使用密码登录。', '撤销人脸模板', { type: 'warning' }) }
  catch { if (id === generation) busy.value = false; return }
  if (!mounted || id !== generation) return
  stopCamera()
  const revokeId = generation
  busy.value = true
  try {
    await revokeFaceTemplate()
    if (!mounted || revokeId !== generation) return
    images.value = []
    await Promise.all([refreshStatus(), refreshEvents()])
    if (mounted && revokeId === generation) ElMessage.success('刷脸登录已停用，特征正在清理')
  } catch { if (mounted && revokeId === generation) void refreshEvents() }
  finally { if (revokeId === generation) busy.value = false }
}
function releaseCamera() {
  window.clearInterval(timer); timer = 0
  stream?.getTracks().forEach(track => track.stop()); stream = null
  if (videoRef.value) videoRef.value.srcObject = null
  cameraActive.value = false; detection.value = null
  goodPreviews = 0
}
function stopCamera() { generation += 1; registerAbort?.abort(); registerAbort = null; releaseCamera(); cameraStarting.value = false; busy.value = false; scanPhase.value = 'idle'; scanMessage.value = '' }
</script>

<style scoped>
.selected-files { display: flex; gap: 12px; flex-wrap: wrap; }
.login-readiness-alert { margin-top: 16px; }
.selected-files figure { margin: 0; max-width: 130px; font-size: 12px; overflow-wrap: anywhere; }
.selected-files img { width: 100px; height: 100px; object-fit: cover; border-radius: 6px; }

.security-content {
  max-width: 860px;
  padding: 24px;
  background: var(--mes-bg-card, #fff);
  border: 1px solid var(--mes-border-color, #e5e7eb);
  border-radius: 8px;
}

.status-row,
.actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.status-row h2 {
  margin: 0;
  font-size: 18px;
}

.status-row p,
.notice {
  color: var(--mes-text-secondary, #6b7280);
  font-size: 13px;
  line-height: 1.6;
}

.camera-area {
  position: relative;
  display: grid;
  width: min(100%, 420px);
  aspect-ratio: 4 / 3;
  margin: 22px 0 16px;
  overflow: hidden;
  background: #111827;
  border-radius: 6px;
}

.camera-area video {
  width: 100%;
  height: 100%;
  object-fit: contain;
}

.camera-placeholder {
  display: grid;
  place-content: center;
  justify-items: center;
  gap: 10px;
  color: #d1d5db;
}

.camera-placeholder .el-icon {
  font-size: 28px;
}

.privacy-facts { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 14px; }
.privacy-facts span { padding: 5px 10px; border-radius: 6px; font-size: 12px; background: #eef5f0; color: #49745b; }
.status-row { flex-wrap: wrap; }
.status-row > div { flex: 1 1 230px; }

.actions {
  justify-content: flex-start;
  flex-wrap: wrap;
  margin-top: 18px;
}

.readiness-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 16px;
  margin-top: 12px;
  color: var(--mes-text-secondary, #6b7280);
  font-size: 12px;
}

@media (max-width: 560px) {
  .readiness-grid { grid-template-columns: 1fr; }
}
</style>
