<template>
  <span class="xinglan-art" :class="`is-${variant}`">
    <picture v-if="!failed"><source :srcset="variant === 'chibi' ? chibiWebp : variant === 'avatar' ? avatarWebp : portraitWebp" type="image/webp" /><img :src="variant === 'chibi' ? chibi : variant === 'avatar' ? avatar : portrait" :alt="alt" :aria-hidden="!alt ? true : undefined" draggable="false" decoding="async" @error="failed = true" /></picture>
    <span v-else class="art-fallback" :role="alt ? 'img' : undefined" :aria-label="alt || undefined" :aria-hidden="!alt ? true : undefined"><slot name="fallback"><el-icon><Cpu /></el-icon></slot></span>
  </span>
</template>

<script setup lang="ts">
import { ref, watch } from 'vue'
import { Cpu } from '@element-plus/icons-vue'
import portrait from '@/assets/mascot/xinglan-portrait.png'
import chibi from '@/assets/mascot/xinglan-chibi.png'
import avatar from '@/assets/mascot/xinglan-avatar.png'
import portraitWebp from '@/assets/mascot/xinglan-portrait.webp'
import chibiWebp from '@/assets/mascot/xinglan-chibi.webp'
import avatarWebp from '@/assets/mascot/xinglan-avatar.webp'
const props = withDefaults(defineProps<{ variant?: 'portrait' | 'chibi' | 'avatar'; alt?: string }>(), { variant: 'portrait', alt: '' })
const failed = ref(false)
watch(() => props.variant, () => { failed.value = false })
</script>

<style scoped lang="scss">
.xinglan-art { display: inline-block; position: relative; flex-shrink: 0; vertical-align: middle; }
picture { display: block; width: 100%; height: 100%; }
img { display: block; width: 100%; height: 100%; object-fit: contain; user-select: none; }
.is-portrait { width: 180px; height: 260px; }
.is-chibi { width: 82px; height: 100px; }
.is-avatar { width: 100%; height: 100%; overflow: hidden; border-radius: inherit; background: #edf5f0; }
.is-avatar img { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; }
.art-fallback { display: grid; place-items: center; width: 100%; height: 100%; border-radius: inherit; color: #397e68; background: #eff6f2; font-size: 28px; }
.is-avatar .art-fallback { font-size: 17px; }
@media (max-height: 760px) { .is-portrait { height: 205px; } }
</style>
