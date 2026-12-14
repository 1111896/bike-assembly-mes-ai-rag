<template>
  <div ref="root" class="xinglan-companion" :class="{ 'is-welcome': welcome }" :data-state="state">
    <button ref="entry" class="xinglan-entry" type="button" aria-label="打开星澜助手" title="星澜 · 你的工作台伙伴" :aria-expanded="panelOpen && !drawerOpen" :aria-controls="panelOpen && !drawerOpen ? 'xinglan-card' : undefined" @click="togglePanel">
      <XinglanArt variant="avatar" /><span class="entry-dot" :class="`state-${state}`" />
    </button>
    <div v-if="!welcome && !collapsed && !drawerOpen" ref="dock" class="xinglan-dock" :style="dockStyle">
      <button class="dock-hide" type="button" aria-label="收起星澜" title="收起星澜" @click="collapse"><el-icon><Close /></el-icon></button>
      <span class="companion-bubble" role="status">{{ statusText }}</span>
      <button class="mascot-button" :class="{ 'is-dragging': dragging, 'is-greeting': greeting }" type="button" aria-label="和星澜打个招呼，可拖动" :aria-expanded="panelOpen" @pointerdown="beginDrag" @click="greetAndToggle"><XinglanArt variant="chibi" /></button>
      <span class="dock-name">星澜 <i /> 陪你一起</span>
    </div>
    <section v-if="panelOpen && !drawerOpen" id="xinglan-card" class="xinglan-card" aria-label="星澜助手" @keydown.esc.stop="closePanel">
      <div class="card-heading"><span class="card-avatar"><XinglanArt variant="avatar" /></span><div><strong>星澜</strong><small>你的工作台伙伴</small></div><button type="button" aria-label="关闭星澜卡片" @click="closePanel"><el-icon><Close /></el-icon></button></div>
      <p>查知识、理关系、看生产，我陪你一起把问题理清楚。</p>
      <div class="card-status" role="status"><i :class="`state-${state}`" />{{ statusText }}</div>
      <span class="question-label">可以从这些问题开始</span>
      <button v-for="question in suggestions" :key="question" class="mascot-question" type="button" :disabled="busy" @click="chooseQuestion(question)">{{ question }}<el-icon><ArrowRight /></el-icon></button>
      <div class="card-footer"><span>点选后填入输入框</span><button type="button" @click="collapse">收起陪伴</button></div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ArrowRight, Close } from '@element-plus/icons-vue'
import XinglanArt from './XinglanArt.vue'

const props = defineProps<{ welcome: boolean; busy: boolean; outcome: 'idle' | 'success' | 'error' | 'notice'; drawerOpen: boolean; suggestions: string[] }>()
const emit = defineEmits<{ suggest: [question: string] }>()
const storageKey = 'mes.xinglan.collapsed.v1'
const positionStorageKey = 'mes.xinglan.position.v1'
function readPreference() { try { return localStorage.getItem(storageKey) !== 'false' } catch { return true } }
function readPosition(): { left: number; top: number } | null {
  try {
    const value = JSON.parse(localStorage.getItem(positionStorageKey) || 'null') as { left?: unknown; top?: unknown } | null
    return value && Number.isFinite(value.left) && Number.isFinite(value.top)
      ? { left: Number(value.left), top: Number(value.top) }
      : null
  } catch { return null }
}
const collapsed = ref(readPreference())
const panelOpen = ref(false)
const root = ref<HTMLElement>()
const entry = ref<HTMLButtonElement>()
const dock = ref<HTMLElement>()
const dockPosition = ref(readPosition())
const dragging = ref(false)
const greeting = ref(false)
const dockStyle = computed(() => dockPosition.value
  ? { left: `${dockPosition.value.left}px`, top: `${dockPosition.value.top}px`, right: 'auto', bottom: 'auto' }
  : undefined)
const feedback = ref(props.outcome)
const state = computed(() => props.busy ? 'thinking' : feedback.value)
const statusText = computed(() => ({ idle: '有问题，叫我就好', thinking: '正在整理思路…', success: '整理好了', error: '这次没完成，可以重试', notice: '整理了现有依据，请核对来源' })[state.value])
let activePointer: { id: number; offsetX: number; offsetY: number; startX: number; startY: number; moved: boolean } | null = null
let suppressClickUntil = 0
let greetingTimer = 0
watch(() => props.outcome, (value, _, cleanup) => {
  feedback.value = value
  if (value === 'idle') return
  const timer = window.setTimeout(() => { feedback.value = 'idle' }, 5000)
  cleanup(() => window.clearTimeout(timer))
})
watch(collapsed, value => { try { localStorage.setItem(storageKey, String(value)) } catch { /* Optional preference can remain in memory. */ } })
watch(() => props.drawerOpen, open => { if (open) panelOpen.value = false })
watch(() => props.welcome, () => { panelOpen.value = false })
function togglePanel() {
  if (props.drawerOpen) return
  collapsed.value = false
  panelOpen.value = !panelOpen.value
  if (panelOpen.value) nextTick(() => root.value?.querySelector<HTMLButtonElement>('.card-heading button')?.focus())
}
function greetAndToggle() {
  if (Date.now() < suppressClickUntil) { suppressClickUntil = 0; return }
  greeting.value = true
  window.clearTimeout(greetingTimer)
  greetingTimer = window.setTimeout(() => { greeting.value = false }, 900)
  togglePanel()
}
function clampPosition(left: number, top: number) {
  const bounds = dock.value?.getBoundingClientRect()
  const width = bounds?.width || 100
  const height = bounds?.height || 120
  return {
    left: Math.max(0, Math.min(left, window.innerWidth - width)),
    top: Math.max(0, Math.min(top, window.innerHeight - height)),
  }
}
function beginDrag(event: PointerEvent) {
  if (event.button !== 0 || !dock.value) return
  const bounds = dock.value.getBoundingClientRect()
  activePointer = {
    id: event.pointerId,
    offsetX: event.clientX - bounds.left,
    offsetY: event.clientY - bounds.top,
    startX: event.clientX,
    startY: event.clientY,
    moved: false,
  }
}
function moveDrag(event: PointerEvent) {
  if (!activePointer || activePointer.id !== event.pointerId || !dock.value) return
  const deltaX = event.clientX - activePointer.startX
  const deltaY = event.clientY - activePointer.startY
  if (!activePointer.moved && Math.hypot(deltaX, deltaY) < 4) return
  activePointer.moved = true
  dragging.value = true
  dockPosition.value = clampPosition(event.clientX - activePointer.offsetX, event.clientY - activePointer.offsetY)
}
function endDrag(event: PointerEvent) {
  if (!activePointer || activePointer.id !== event.pointerId) return
  if (activePointer.moved && dockPosition.value) {
    if (event.type === 'pointerup') suppressClickUntil = Date.now() + 350
    try { localStorage.setItem(positionStorageKey, JSON.stringify(dockPosition.value)) } catch { /* Position can remain in memory. */ }
  }
  activePointer = null
  dragging.value = false
}
function keepDockInViewport() {
  if (dockPosition.value) dockPosition.value = clampPosition(dockPosition.value.left, dockPosition.value.top)
}
function closePanel() { panelOpen.value = false; nextTick(() => entry.value?.focus()) }
function collapse() { collapsed.value = true; closePanel() }
function chooseQuestion(question: string) { if (!props.busy) { panelOpen.value = false; emit('suggest', question) } }
function outsideClick(event: PointerEvent) { if (panelOpen.value && event.target instanceof Node && !root.value?.contains(event.target)) panelOpen.value = false }
onMounted(() => {
  document.addEventListener('pointerdown', outsideClick)
  document.addEventListener('pointermove', moveDrag)
  document.addEventListener('pointerup', endDrag)
  document.addEventListener('pointercancel', endDrag)
  window.addEventListener('resize', keepDockInViewport)
  nextTick(keepDockInViewport)
})
onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', outsideClick)
  document.removeEventListener('pointermove', moveDrag)
  document.removeEventListener('pointerup', endDrag)
  document.removeEventListener('pointercancel', endDrag)
  window.removeEventListener('resize', keepDockInViewport)
  window.clearTimeout(greetingTimer)
})
</script>

<style scoped lang="scss">
.xinglan-companion { display: contents; color: var(--ai-text,#3f6154); }
button { font: inherit; cursor: pointer; }
button:focus-visible { outline: 2px solid var(--ai-success,#5c9e86); outline-offset: 3px; }
.xinglan-entry { position: relative; display: block; width: 32px; height: 32px; padding: 0; margin-right: 6px; border: 1px solid var(--ai-line,#d8e7df); border-radius: 50%; background: var(--ai-soft,#f2f7f3); }
.entry-dot { position: absolute; bottom: -1px; right: -1px; width: 7px; height: 7px; border: 2px solid var(--ai-surface,#fff); box-sizing: content-box; border-radius: 50%; background: var(--ai-success,#89b69e); }
.entry-dot.state-thinking { background: var(--ai-success,#5d9e87); animation: xinglan-pulse 1.4s infinite; }
.entry-dot.state-error { background: var(--ai-warning,#bf8767); }
.entry-dot.state-notice { background: var(--ai-warning,#b9a16a); }
.xinglan-dock { position: fixed; z-index: 30; right: 18px; bottom: 22px; width: 100px; display: flex; flex-direction: column; align-items: center; gap: 5px; }
.dock-hide { position: absolute; top: -23px; right: 0; display: grid; place-items: center; width: 24px; height: 24px; padding: 0; border: 1px solid var(--ai-line,#e5ede7); border-radius: 50%; background: var(--ai-surface,#fff); color: var(--ai-muted,#91a598); }
.companion-bubble { max-width: 108px; border: 1px solid var(--ai-line,#e3ede6); border-radius: 11px 11px 3px 11px; background: var(--ai-soft,#f8fbf8); padding: 6px 8px; color: var(--ai-muted,#799583); font-size: 9px; line-height: 1.5; text-align: center; }
.mascot-button { border: 0; padding: 0; background: transparent; line-height: 0; animation: xinglan-float 4.5s ease-in-out infinite; filter: drop-shadow(0 5px 5px #3b755617); touch-action: none; user-select: none; cursor: grab; }
.mascot-button.is-dragging { animation: none; cursor: grabbing; }
.mascot-button.is-greeting { animation: xinglan-greet .8s ease-in-out 1; }
[data-state='thinking'] .mascot-button { animation-duration: 2.3s; }
[data-state='error'] .mascot-button, [data-state='notice'] .mascot-button { animation: none; }
[data-state='success'] .mascot-button { animation: xinglan-greet .8s ease-in-out 2; }
.dock-name { font-size: 10px; color: var(--ai-muted,#88a291); display: flex; align-items: center; gap: 5px; }
.dock-name i { height: 3px; width: 3px; border-radius: 50%; background: var(--ai-success,#a9c4b1); }
.xinglan-card { position: absolute; z-index: 8; top: auto; bottom: 198px; right: 18px; width: 300px; max-width: calc(100% - 32px); max-height: calc(100% - 90px); overflow-y: auto; padding: 18px; box-sizing: border-box; border: 1px solid var(--ai-line,#dfeae3); border-radius: 18px; box-shadow: 0 12px 40px #244b3918; background: var(--ai-glass,#fffffff9); backdrop-filter: blur(12px); text-align: left; }
.is-welcome .xinglan-card { top: 64px; bottom: auto; }
.card-heading { display: flex; align-items: center; gap: 10px; }
.card-avatar { display: block; width: 40px; height: 40px; border-radius: 13px; overflow: hidden; border: 1px solid var(--ai-line,#e2ede5); }
.card-heading strong { display: block; font-size: 15px; font-weight: 600; }
.card-heading small { display: block; font-size: 10px; margin-top: 4px; color: var(--ai-muted,#97aa9c); }
.card-heading button { display: grid; place-items: center; margin-left: auto; width: 28px; height: 28px; padding: 0; border: 0; border-radius: 8px; background: var(--ai-soft,#f3f7f3); color: var(--ai-muted,#8a9e90); }
.xinglan-card p { margin: 15px 0 10px; font-size: 12px; line-height: 1.8; color: var(--ai-muted,#7c9384); }
.card-status { display: flex; gap: 6px; align-items: center; font-size: 10px; color: var(--ai-muted,#769580); }
.card-status i { width: 5px; height: 5px; border-radius: 50%; background: var(--ai-success,#87b299); }
.card-status .state-error { background: var(--ai-warning,#bf8767); }
.question-label { display: block; margin: 18px 0 8px; color: var(--ai-muted,#98a99c); font-size: 10px; }
.mascot-question { width: 100%; display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-top: 6px; padding: 10px; border: 1px solid var(--ai-line,#e6eee7); border-radius: 9px; background: var(--ai-soft,#f8fbf8); color: var(--ai-text,#62816c); font-size: 11px; line-height: 1.6; text-align: left; }
.mascot-question:hover { background: var(--ai-hover,#eef6ef); }
.mascot-question:disabled { opacity: .5; cursor: default; }
.mascot-question .el-icon { flex-shrink: 0; }
.card-footer { display: flex; justify-content: space-between; align-items: center; margin-top: 14px; font-size: 10px; color: var(--ai-muted,#a1afa4); }
.card-footer button { padding: 3px 0; border: 0; color: var(--ai-muted,#7c9785); background: transparent; font-size: 10px; }
@container (max-width: 1059px) { .xinglan-dock { display: none; } .xinglan-card { top: 70px; bottom: auto; } }
@media (max-width: 1179px) { .xinglan-dock { display: none; } .xinglan-card { top: 70px; bottom: auto; } }
@media (max-width: 760px) { .xinglan-card { top: 100px; right: 12px; max-height: calc(100% - 112px); } }
@keyframes xinglan-float { 50% { transform: translateY(-5px); } }
@keyframes xinglan-pulse { 50% { opacity: .4; } }
@keyframes xinglan-greet { 35% { transform: rotate(-4deg) translateY(-3px); } 70% { transform: rotate(3deg); } }
@media (prefers-reduced-motion: reduce) { .mascot-button, .entry-dot.state-thinking { animation: none !important; } }
</style>
