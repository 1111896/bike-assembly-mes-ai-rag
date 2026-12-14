<template>
  <div class="detection-overlay" :class="{ 'detection-overlay--good': detection?.quality }" aria-hidden="true">
    <div v-if="!detection?.boxes.length" class="alignment-guide" />
    <div v-for="(box, index) in detection?.boxes || []" :key="index" class="detection-box" :style="{ left: `${(mirrored ? 1 - box.x - Math.min(box.width, 1 - box.x) : box.x) * 100}%`, top: `${box.y * 100}%`, width: `${Math.min(box.width, 1 - box.x) * 100}%`, height: `${Math.min(box.height, 1 - box.y) * 100}%` }"><span v-if="detection?.quality" class="scan-line" /></div>
  </div>
</template>

<script setup lang="ts">
import type { FaceDetection } from '@/api/face'
withDefaults(defineProps<{ detection: FaceDetection | null; mirrored?: boolean }>(), { mirrored: false })
</script>

<style scoped>
.detection-overlay { position: absolute; inset: 0; pointer-events: none; overflow: hidden; }
.alignment-guide { position: absolute; inset: 12% 25%; border: 2px dashed #ffffffb3; border-radius: 44%; }
.detection-box { position: absolute; box-sizing: border-box; border: 2px solid #f3c861; border-radius: 14px; transition: left .2s, top .2s, width .2s, height .2s; overflow: hidden; }
.detection-overlay--good .detection-box { border-color: #60d399; box-shadow: 0 0 15px #60d39933; }
.scan-line { position: absolute; top: 5%; left: 0; right: 0; height: 2px; background: #8df0bd; box-shadow: 0 0 12px #60d399; animation: scan 1.8s ease-in-out infinite alternate; }
@keyframes scan { to { top: 95%; } }
@media (prefers-reduced-motion: reduce) { .detection-box { transition: none; } .scan-line { animation: none; top: 50%; } }
</style>
