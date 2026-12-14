<template>
  <nav class="workspace-nav" aria-label="AI 工作台导航">
    <button v-for="(item, index) in items" :key="item.key" type="button"
      :class="{ active: active === item.key, 'resource-start': index === 3 }"
      :aria-current="active === item.key ? 'page' : undefined" @click="$emit('navigate', item.key)">
      <el-icon><component :is="item.icon" /></el-icon><span>{{ item.label }}</span>
      <small v-if="item.key === 'chat'" aria-hidden="true">星澜</small>
    </button>
  </nav>
</template>

<script setup lang="ts">
import type { Component } from 'vue'
defineProps<{ items: { key: string; label: string; icon: Component }[]; active: string }>()
defineEmits<{ navigate: [key: string] }>()
</script>

<style scoped>
.workspace-nav{display:grid;gap:4px}
button{display:flex;align-items:center;gap:11px;min-height:38px;width:100%;padding:8px 12px;border:0;border-radius:6px;background:transparent;color:var(--ai-muted,#6b716c);font:inherit;font-size:14px;text-align:left;cursor:pointer;transition:background .15s,color .15s}
button:hover{background:var(--ai-hover,#ededeb);color:var(--ai-ink,#262a28)}
button.active{background:var(--ai-selected,#e8ebe5);color:var(--ai-ink,#262a28);font-weight:600}
button.resource-start{margin-top:18px}
.el-icon{font-size:17px;color:inherit}
small{margin-left:auto;font-size:12px;font-weight:400;color:var(--ai-muted,#777e76)}
button:focus-visible{outline:2px solid var(--ai-success,#53745e);outline-offset:2px}
@media(pointer:coarse){button{min-height:44px}}
@media(prefers-reduced-motion:reduce){button{transition:none}}
</style>
