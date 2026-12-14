<template>
  <div class="task-table-wrap">
    <table class="task-table" aria-label="业务任务列表">
      <thead><tr><th scope="col">任务</th><th scope="col">状态</th><th scope="col" class="task-meta-column">检索方式</th><th scope="col" class="task-time-column">更新</th><th scope="col" class="task-actions-column"><span class="sr-only">操作</span></th></tr></thead>
      <tbody>
        <tr v-for="task in tasks" :key="task.taskId" tabindex="-1" @contextmenu.prevent="openMenu(task, $event)">
          <td><button type="button" class="task-card" @click="$emit('select', task.taskId)">
            <el-icon><component :is="task.taskType === 'PLAN' ? Calendar : Document" /></el-icon>
            <span class="task-card-copy"><strong>{{ task.title }}</strong><small>{{ task.taskType === 'PLAN' ? '排产建议' : '业务分析' }} · {{ task.provider === 'LOCAL' ? '本地模型' : '云端模型' }}</small></span>
          </button></td>
          <td><span class="task-status" :class="'status-' + task.status.toLowerCase()"><i />{{ taskLabels[task.status] || task.status }}</span></td>
          <td class="task-meta-column">{{ modeLabel(task.retrievalMode) }}</td>
          <td class="task-time-column"><time :datetime="task.updatedAt || task.createdAt">{{ formatTime(task.updatedAt || task.createdAt) }}</time></td>
          <td class="task-actions-column"><button ref="actionButtons" type="button" class="task-action-button" :aria-label="'任务操作：' + task.title" aria-haspopup="menu" :aria-expanded="menu?.task.taskId === task.taskId" @click.stop="toggleMenu(task, $event)" @keydown="onActionKeydown(task, $event)"><el-icon><MoreFilled /></el-icon></button></td>
        </tr>
      </tbody>
    </table>
    <Teleport to="body">
      <div v-if="menu" class="task-menu-layer" @pointerdown.self="closeMenu">
        <div ref="menuElement" class="task-context-menu" role="menu" aria-label="任务操作" :style="{ left: menu.x + 'px', top: menu.y + 'px' }" @keydown="onMenuKeydown">
          <button role="menuitem" type="button" @click="run('open')">打开详情</button>
          <button v-if="canContinue(menu.task)" role="menuitem" type="button" @click="run('continue')">继续对话</button>
          <button role="menuitem" type="button" @click="run('copy-question')">复制任务问题</button>
          <button v-if="hasResult(menu.task)" role="menuitem" type="button" @click="run('copy-result')">复制结果</button>
          <span v-if="taskActive(menu.task.status) || canRetry(menu.task.status)" class="task-menu-divider" />
          <button v-if="taskActive(menu.task.status)" role="menuitem" type="button" class="danger-item" @click="run('cancel')">取消任务</button>
          <button v-if="canRetry(menu.task.status)" role="menuitem" type="button" @click="run('retry')">重试任务</button>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { Calendar, Document, MoreFilled } from '@element-plus/icons-vue'
import { taskActive, taskLabels, type AiTask } from '@/api/aiTasks'

type TaskAction = 'open' | 'continue' | 'copy-question' | 'copy-result' | 'cancel' | 'retry'
defineProps<{ tasks: AiTask[] }>()
const emit = defineEmits<{ select: [id: string]; action: [action: TaskAction, task: AiTask] }>()
const menu = ref<{ task: AiTask; x: number; y: number } | null>(null)
const menuElement = ref<HTMLElement>()
let opener: HTMLElement | null = null

function canContinue(task: AiTask) { return task.taskType === 'ANALYSIS' && !taskActive(task.status) && !['FAILED', 'CANCELLED', 'NO_EVIDENCE'].includes(task.status) }
function hasResult(task: AiTask) { return !taskActive(task.status) && !['FAILED', 'CANCELLED'].includes(task.status) }
function canRetry(status: string) { return ['FAILED', 'CANCELLED', 'DEGRADED', 'NO_EVIDENCE', 'FALLBACK'].includes(status) }
function position(event: MouseEvent, task: AiTask) {
  const width = 190, height = 220
  const x = Math.max(8, Math.min(event.clientX, window.innerWidth - width - 8))
  const y = Math.max(8, Math.min(event.clientY, window.innerHeight - height - 8))
  opener = event.currentTarget instanceof HTMLElement ? event.currentTarget : null
  menu.value = { task, x, y }
  void nextTick(() => menuElement.value?.querySelector<HTMLElement>('[role="menuitem"]')?.focus())
}
function openMenu(task: AiTask, event: MouseEvent) { position(event, task) }
function toggleMenu(task: AiTask, event: MouseEvent) {
  if (menu.value?.task.taskId === task.taskId) { closeMenu(); return }
  position(event, task)
}
function onActionKeydown(task: AiTask, event: KeyboardEvent) {
  if (event.key === 'ContextMenu' || (event.shiftKey && event.key === 'F10')) {
    event.preventDefault()
    const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
    position({ clientX: rect.left, clientY: rect.bottom, currentTarget: event.currentTarget } as MouseEvent, task)
  }
}
function closeMenu() {
  menu.value = null
  void nextTick(() => opener?.focus())
}
function run(action: TaskAction) {
  if (!menu.value) return
  const task = menu.value.task
  menu.value = null
  if (action === 'open') emit('select', task.taskId)
  else emit('action', action, task)
}
function onMenuKeydown(event: KeyboardEvent) {
  const items = [...(menuElement.value?.querySelectorAll<HTMLElement>('[role="menuitem"]') || [])]
  const index = items.indexOf(document.activeElement as HTMLElement)
  if (event.key === 'Escape') { event.preventDefault(); closeMenu(); return }
  if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    const next = (index + (event.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length
    items[next]?.focus()
  }
}
function modeLabel(mode: string) { return ({ RAG: '文档 RAG', GRAPHRAG: '图谱 GraphRAG', FUSED: '融合检索' } as Record<string, string>)[mode] || mode }
function formatTime(date?: string) { return date ? new Date(date).toLocaleString('zh-CN', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' }) : '—' }
</script>

<style scoped>
.task-table-wrap{container:ai-task-table / inline-size;min-width:0;width:100%}
.task-table{width:100%;border-collapse:collapse;text-align:left;table-layout:fixed;color:var(--ai-muted,#737a73);font-size:12px}
th{font-weight:400;padding:11px 12px;border-bottom:1px solid var(--ai-line,#e7e9e5)}
th:first-child,td:first-child{padding-left:0;width:48%}
th:nth-child(2){width:14%}
.task-meta-column{width:16%}
.task-time-column{width:17%;text-align:right;white-space:nowrap}
.task-actions-column{width:5%;text-align:right}
td{padding:10px 8px;border-bottom:1px solid var(--ai-line,#e7e9e5);vertical-align:middle}
td:last-child,th:last-child{padding-right:0}
tr:hover td{background:var(--ai-hover,#fafbf9)}
.task-card{display:flex;align-items:flex-start;gap:11px;width:100%;min-width:0;border:0;padding:3px 0;background:transparent;text-align:left;font:inherit;cursor:pointer;color:var(--ai-ink,#303630)}
.task-card>.el-icon{font-size:16px;margin-top:3px;flex-shrink:0;color:var(--ai-muted,#7a8378)}
.task-card-copy{min-width:0}
.task-card-copy strong{display:block;font-size:14px;font-weight:500;line-height:1.6;overflow-wrap:anywhere}
.task-card-copy small{display:block;margin-top:4px;font-size:12px;color:var(--ai-muted,#7b8279)}
.task-status{display:inline-flex;align-items:center;gap:6px;font-size:12px;white-space:nowrap;color:var(--ai-muted,#727a72)}
.task-status i{height:5px;width:5px;border-radius:50%;background:currentColor;flex-shrink:0}
.status-completed{color:var(--ai-success,#53745e)}.status-needs_review,.status-degraded,.status-no_evidence,.status-fallback{color:var(--ai-warning,#966b38)}.status-failed{color:var(--ai-danger,#b44942)}
.task-card:focus-visible,.task-action-button:focus-visible{outline:2px solid var(--ai-success,#53745e);outline-offset:3px;border-radius:3px}
.task-action-button{display:inline-grid;place-items:center;width:30px;height:30px;border:0;border-radius:3px;background:transparent;color:var(--ai-muted,#737a73);cursor:pointer}
.task-action-button:hover{background:var(--ai-hover,#f0f2ed);color:var(--ai-ink,#303630)}
.task-menu-layer{position:fixed;inset:0;z-index:4000}
.task-context-menu{position:fixed;z-index:1;display:flex;flex-direction:column;min-width:190px;padding:5px;background:var(--ai-surface,#fff);border:1px solid var(--ai-line,#dfe3dc);border-radius:4px;box-shadow:0 8px 28px #20282024}
.task-context-menu button{border:0;background:transparent;text-align:left;padding:9px 11px;border-radius:2px;color:var(--ai-ink,#303630);font:inherit;font-size:13px;cursor:pointer}
.task-context-menu button:hover,.task-context-menu button:focus-visible{background:var(--ai-hover,#f2f4ef);outline:0}
.task-context-menu .danger-item{color:var(--ai-danger,#b44942)}
.task-menu-divider{height:1px;background:var(--ai-line,#e7e9e5);margin:4px 6px}
.sr-only{position:absolute;width:1px;height:1px;padding:0;margin:-1px;overflow:hidden;clip:rect(0,0,0,0);white-space:nowrap;border:0}
@container ai-task-table (max-width:759px){.task-meta-column{display:none}th:first-child,td:first-child{width:56%}th:nth-child(2){width:20%}.task-time-column{width:19%}.task-actions-column{width:5%}}
@container ai-task-table (max-width:479px){.task-time-column{display:none}th:first-child,td:first-child{width:64%}th:nth-child(2){width:28%}.task-actions-column{width:8%}td,th{padding:10px 5px}.task-card{gap:8px}.task-card-copy strong{font-size:13px}.task-card-copy small,.task-status{font-size:12px}}
@media(pointer:coarse){.task-card{min-height:44px;align-items:center}.task-action-button{width:40px;height:40px}}
</style>
