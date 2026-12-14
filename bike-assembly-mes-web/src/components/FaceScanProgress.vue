<template>
  <section class="scan-progress" :class="`scan-progress--${phase}`" aria-label="人脸识别进度">
    <ol>
      <li v-for="(label, index) in labels" :key="label" :class="{ active: active === index, done: active > index || phase === 'success' }">
        <span aria-hidden="true">{{ active > index || phase === 'success' ? '✓' : index + 1 }}</span>
        <small>{{ label }}</small>
      </li>
    </ol>
    <p role="status" aria-live="polite">{{ message || defaultMessage }}</p>
  </section>
</template>

<script setup lang="ts">
import { computed } from 'vue'
const props = withDefaults(defineProps<{ phase: 'idle' | 'prepare' | 'detect' | 'capture' | 'verify' | 'success' | 'error'; captured?: number; message?: string }>(), { captured: 0, message: '' })
const labels = ['相机准备', '画面检测', '三帧采集', '服务端核验', '结果']
const active = computed(() => ({ idle: -1, prepare: 0, detect: 1, capture: 2, verify: 3, success: 4, error: -1 })[props.phase])
const defaultMessage = computed(() => ({ idle: '相机仅在你开启后使用，取消或离开页面会自动关闭。', prepare: '正在准备摄像头…', detect: '请正视镜头，等待画面合格。', capture: `已采集 ${props.captured} / 3 帧，请保持稳定。`, verify: '相机已关闭，正在进行活体与身份核验…', success: '识别成功', error: '本次识别未完成，可以重试。' })[props.phase])
</script>

<style scoped>
.scan-progress { width: 100%; padding: 14px; border: 1px solid var(--mes-border-color, #dfe6e4); border-radius: 12px; background: var(--mes-bg-card, #f9fbfa); box-sizing: border-box; }
ol { display: flex; justify-content: space-between; gap: 5px; list-style: none; padding: 0; margin: 0; }
li { display: flex; flex: 1; align-items: center; flex-direction: column; gap: 6px; color: #87928f; text-align: center; }
li span { display: grid; place-items: center; width: 24px; height: 24px; border: 1px solid #d7dfdb; border-radius: 50%; font-size: 12px; }
li small { font-size: 11px; white-space: nowrap; }
li.active { color: #346953; }
li.active span { background: #e7f3ec; border-color: #72a78a; box-shadow: 0 0 0 4px #72a78a18; }
li.done { color: #347556; }
li.done span { background: #347556; border-color: #347556; color: #fff; }
p { margin: 12px 0 0; font-size: 12px; line-height: 1.6; color: var(--mes-text-secondary, #67736d); overflow-wrap: anywhere; }
.scan-progress--success p { color: #347556; }
.scan-progress--error p { color: #b54738; }
</style>
