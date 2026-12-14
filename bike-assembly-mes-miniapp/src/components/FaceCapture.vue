<template>
  <!-- #ifdef MP-WEIXIN -->
  <view v-if="active" class="face-overlay">
    <camera id="faceCaptureCamera" class="face-camera" device-position="front" flash="off" @initdone="onReady" @error="onError" @stop="cancel" />
    <cover-view class="face-guide" :class="{ valid: quality }" />
    <cover-view class="face-panel">
      <cover-view class="face-title">请将本人面部放入框内</cover-view>
      <cover-view class="face-message">{{ message }}</cover-view>
      <cover-view class="face-cancel" @tap="cancel">取消，返回密码登录或设置</cover-view>
    </cover-view>
  </view>
  <!-- #endif -->
</template>

<script setup lang="ts">
import { onBeforeUnmount, ref } from 'vue'
import { faceChallengeApi, faceDetectionApi } from '@/api/auth'

export interface FaceCaptureResult { frames: [string, string, string]; challengeId?: string }
const active = ref(false)
const quality = ref(false)
const message = ref('正在启动相机，请允许相机权限')
let context: UniApp.CameraContext | null = null
let generation = 0
let running = false
let requireChallenge = false
let pendingChallengeId: string | undefined
let timeout: ReturnType<typeof setTimeout> | undefined
let resolver: ((result: FaceCaptureResult | null) => void) | null = null

function platformErrorMessage(error: any, fallback: string): string {
  const detail = String(error?.errMsg || error?.message || '').trim()
  const code = error?.errCode ?? error?.errno ?? error?.code
  if (!detail) return code === undefined ? fallback : `${fallback}（${code}）`
  return code === undefined || detail.includes(String(code)) ? detail : `${detail}（${code}）`
}

function finish(result: FaceCaptureResult | null) {
  generation += 1
  active.value = false
  quality.value = false
  pendingChallengeId = undefined
  context = null
  running = false
  clearTimeout(timeout)
  const resolve = resolver
  resolver = null
  resolve?.(result)
}
function cancel() { finish(null) }
function onError(error: any) {
  const detail = platformErrorMessage(error, '相机启动失败')
  console.warn('[face-capture] camera error', detail)
  cancel()
  uni.showToast({ title: detail, icon: 'none' })
}
function capture(login = false, challengeId?: string): Promise<FaceCaptureResult | null> {
  cancel()
  // #ifndef MP-WEIXIN
  uni.showToast({ title: '请在微信小程序中使用相机采集', icon: 'none' })
  return Promise.resolve(null)
  // #endif
  // #ifdef MP-WEIXIN
  requireChallenge = login
  pendingChallengeId = challengeId
  message.value = '正在启动相机，请允许相机权限'
  active.value = true
  timeout = setTimeout(() => {
    cancel()
    uni.showToast({ title: '采集超时，请重试或使用密码登录', icon: 'none' })
  }, 45000)
  return new Promise(resolve => { resolver = resolve })
  // #endif
}
function readFrame(): Promise<string> {
  return new Promise((resolve, reject) => {
    if (!context) return reject(new Error('相机已关闭'))
    context.takePhoto({
      quality: 'normal',
      success: photo => {
        const fs = uni.getFileSystemManager()
        fs.readFile({
          filePath: photo.tempImagePath, encoding: 'base64',
          success: result => resolve(String(result.data)),
          fail: error => reject(new Error(platformErrorMessage(error, '无法读取相机画面'))),
          complete: () => fs.unlink({ filePath: photo.tempImagePath, fail: () => {} }),
        })
      },
      fail: error => reject(new Error(platformErrorMessage(error, '相机采集失败'))),
    })
  })
}
function onReady() {
  if (running || !active.value) return
  context = uni.createCameraContext()
  running = true
  const challengeId = pendingChallengeId
  pendingChallengeId = undefined
  void preview(generation, challengeId)
}
async function preview(id: number, initialChallengeId?: string) {
  let frames: string[] = []
  let challengeId = initialChallengeId
  let challengeAt = challengeId ? Date.now() : 0
  try {
    while (id === generation && active.value) {
      const started = Date.now()
      const frame = await readFrame()
      if (id !== generation) return
      const result = await faceDetectionApi(frame)
      if (id !== generation) return
      quality.value = result.quality
      message.value = result.message
      if (!result.quality || (challengeId && Date.now() - challengeAt > 10000)) {
        frames = []
        challengeId = undefined
      } else {
        // The first good preview prepares a fresh session; only subsequent frames are submitted.
        if (requireChallenge && !challengeId) {
          challengeId = (await faceChallengeApi()).challengeId
          challengeAt = Date.now()
          if (id !== generation) return
        } else {
          frames.push(frame)
          message.value = '画面合格，正在采集 ' + frames.length + '/3'
          if (frames.length === 3) {
            finish({ frames: frames as [string, string, string], challengeId })
            return
          }
        }
      }
      await new Promise(resolve => setTimeout(resolve, Math.max(0, 1050 - (Date.now() - started))))
    }
  } catch (error: any) {
    if (id !== generation) return
    const detail = platformErrorMessage(error, '检测暂不可用，请重试')
    console.warn('[face-capture] preview failed', detail)
    cancel()
    uni.showToast({ title: detail, icon: 'none' })
  }
}
onBeforeUnmount(cancel)
defineExpose({ capture, cancel })
</script>

<style scoped>
.face-overlay { position: fixed; z-index: 1000; inset: 0; background: #101820; }
.face-camera { width: 100%; height: 100%; }
.face-guide { position: absolute; left: 20%; top: 18%; width: 60%; height: 42%; border: 4rpx solid #fff; border-radius: 45%; }
.face-guide.valid { border-color: #4ade80; }
.face-panel { position: absolute; bottom: 100rpx; left: 24rpx; right: 24rpx; padding: 24rpx; background: #13243a; text-align: center; }
.face-title { color: #fff; font-size: 28rpx; line-height: 48rpx; }
.face-message { color: #fff; font-size: 26rpx; line-height: 48rpx; }
.face-cancel { color: #93c5fd; font-size: 25rpx; line-height: 72rpx; }
</style>
