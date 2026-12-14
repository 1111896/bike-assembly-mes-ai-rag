<template>
  <div class="flow-editor">
    <div class="flow-tools">
      <div><span class="canvas-badge">DAG</span><strong>{{ editable ? '流程画布' : '执行流程' }}</strong><span class="flow-hint">{{ linking ? '点击目标节点的输入端口完成连接' : editable ? '拖动节点排版 · 点击端口连线' : '节点状态来自本次后端执行' }}</span></div>
      <div class="flow-tool-actions">
        <el-select v-if="editable" v-model="adding" placeholder="添加节点" aria-label="添加节点" @change="addNode"><el-option v-for="type in availableTypes" :key="type" :label="names[type]" :value="type" /></el-select>
        <el-button size="small" @click="layout">自动布局</el-button>
        <button class="zoom-button" aria-label="缩小画布" @click="zoom = Math.max(.5, zoom - .1)">−</button><span class="zoom-value">{{ Math.round(zoom * 100) }}%</span><button class="zoom-button" aria-label="放大画布" @click="zoom = Math.min(1.4, zoom + .1)">+</button>
      </div>
    </div>
    <div class="flow-viewport" :class="{ connecting: linking }">
      <div class="flow-scroll-size" :style="{ width: `${width * zoom}px`, height: `${height * zoom}px` }">
        <div class="flow-surface" :style="{ width: `${width}px`, height: `${height}px`, transform: `scale(${zoom})` }">
          <svg class="flow-wires" :width="width" :height="height" aria-label="流程连线">
            <defs><marker id="flow-arrow" markerWidth="7" markerHeight="7" refX="6" refY="3.5" orient="auto"><path d="M0 0 L7 3.5 L0 7 Z" fill="currentColor" /></marker></defs>
            <g v-for="(edge, index) in modelValue.edges" :key="`${edge[0]}-${edge[1]}-${index}`" :class="['wire', edgeClass(edge), { selected: selectedEdge === index }]">
              <path :d="wirePath(edge)" class="wire-line" marker-end="url(#flow-arrow)" />
              <path v-if="editable" :d="wirePath(edge)" class="wire-hit" tabindex="0" role="button" :aria-label="`选择连线 ${edge[0]} 到 ${edge[1]}`" @click="selectedEdge = index" @keydown.enter="selectedEdge = index" />
            </g>
          </svg>
          <article v-for="node in modelValue.nodes" :key="node.id" class="canvas-node" :class="[`kind-${node.type.toLowerCase()}`, `status-${step(node.id)?.status.toLowerCase() || 'pending'}`]" :style="{ left: `${position(node.id).x}px`, top: `${position(node.id).y}px` }" @pointerdown="beginDrag(node, $event)" @pointermove="moveDrag" @pointerup="endDrag" @pointercancel="endDrag">
            <button v-if="node.type !== 'START' && editable" class="flow-port port-top" :class="{ target: linking }" :aria-label="`连接到${names[node.type]}`" title="输入端口" @pointerdown.stop @click.stop="finishLink(node.id)" />
            <div class="canvas-node-top"><span class="canvas-node-icon"><el-icon><component :is="icons[node.type] || Operation" /></el-icon></span><span class="node-category">{{ category(node.type) }}</span><el-icon v-if="node.type === 'PERMISSION_GUARD'" title="系统强制节点"><Lock /></el-icon><button v-else-if="editable && !protectedTypes.includes(node.type)" class="delete-node" :aria-label="`删除${names[node.type]}`" @pointerdown.stop @click.stop="removeNode(node.id)">×</button></div>
            <h4>{{ names[node.type] || node.type }}</h4><p>{{ descriptions[node.type] }}</p>
            <div class="node-runtime"><span class="node-state-dot" /><span>{{ step(node.id) ? labels[step(node.id)!.status] || step(node.id)!.status : '等待执行' }}</span><span v-if="step(node.id)?.durationMs != null">{{ step(node.id)!.durationMs }} ms</span><span v-if="step(node.id)?.resultCount != null">{{ step(node.id)!.resultCount }} 项</span></div>
            <button v-if="node.type !== 'END' && editable" class="flow-port port-bottom" :class="{ source: linking === node.id }" :aria-label="`从${names[node.type]}连线`" title="点击后选择目标输入端口" @pointerdown.stop @click.stop="linking = linking === node.id ? '' : node.id" />
          </article>
        </div>
      </div>
    </div>
    <div class="flow-legend"><span><i class="legend-completed" />完成</span><span><i class="legend-running" />运行中</span><span><i class="legend-empty" />无匹配 / 回退</span><span><i class="legend-failed" />失败 / 不可用</span><span class="flow-count">{{ modelValue.nodes.length }} 节点 · {{ modelValue.edges.length }} 连线</span></div>
    <div v-if="editable && (linking || selectedEdge >= 0)" class="connection-actions"><span>{{ linking ? '请选择输入端口，或取消连线' : `已选择连线：${modelValue.edges[selectedEdge]?.join(' → ')}` }}</span><el-button v-if="selectedEdge >= 0" size="small" type="danger" plain @click="removeEdge">删除连线</el-button><el-button size="small" @click="linking = ''; selectedEdge = -1">取消选择</el-button></div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { CircleCheck, Cpu, DataAnalysis, Document, Flag, Guide, Lock, Operation, Share, VideoPlay } from '@element-plus/icons-vue'
import type { AiWorkflowDefinition, AiWorkflowNode, AiWorkflowRunStep } from '@/api/ai'
const props = withDefaults(defineProps<{ modelValue: AiWorkflowDefinition; editable?: boolean; runSteps?: AiWorkflowRunStep[] }>(), { editable: false, runSteps: () => [] })
const emit = defineEmits<{ (e: 'update:modelValue', value: AiWorkflowDefinition): void }>()
const names: Record<string, string> = { START: '接收问题', PERMISSION_GUARD: '权限校验', INTENT_ROUTE: '意图路由', MES_READ: '只读 MES 查询', RAG_RETRIEVE: '文档检索', GRAPHRAG_RETRIEVE: '图谱关系检索', LLM_GENERATE: '生成回答', CITATION_VALIDATE: '引用校验', END: '返回结果' }
const descriptions: Record<string, string> = { START: '使用当前会话绑定的流程版本', PERMISSION_GUARD: '核验账号与资料访问范围', INTENT_ROUTE: '识别问题涉及的业务数据域', MES_READ: '按权限读取生产与质量摘要', RAG_RETRIEVE: '查找相关文档与来源标识', GRAPHRAG_RETRIEVE: '检索已审核实体及关系证据', LLM_GENERATE: '使用各分支汇合后的上下文', CITATION_VALIDATE: '核验本次回答的文档引用', END: '保存回答、来源与运行轨迹' }
const icons: Record<string, typeof Document> = { START: VideoPlay, PERMISSION_GUARD: Lock, INTENT_ROUTE: Guide, MES_READ: DataAnalysis, RAG_RETRIEVE: Document, GRAPHRAG_RETRIEVE: Share, LLM_GENERATE: Cpu, CITATION_VALIDATE: CircleCheck, END: Flag }
const labels: Record<string, string> = { RUNNING: '运行中', COMPLETED: '已完成', EMPTY: '无匹配', FAILED: '执行失败', UNAVAILABLE: '服务不可用', SKIPPED: '已跳过', FALLBACK: '回退摘要' }
const protectedTypes = ['START', 'PERMISSION_GUARD', 'LLM_GENERATE', 'CITATION_VALIDATE', 'END']
const availableTypes = computed(() => Object.keys(names).filter(type => !props.modelValue.nodes.some(node => node.type === type)))
const zoom = ref(.85), linking = ref(''), selectedEdge = ref(-1), adding = ref('')
const positions = ref<Record<string, { x: number; y: number }>>({})
let drag: { id: string; startX: number; startY: number; x: number; y: number; moved: boolean } | null = null
function autoPositions() {
  const levels: Record<string, number> = {}
  props.modelValue.nodes.forEach(node => { levels[node.id] = 0 })
  const indegree: Record<string, number> = Object.fromEntries(props.modelValue.nodes.map(node => [node.id, 0]))
  for (const [from, to] of props.modelValue.edges) if (to in indegree && from in indegree) indegree[to]++
  const queue = props.modelValue.nodes.filter(node => indegree[node.id] === 0).map(node => node.id)
  for (let i = 0; i < queue.length; i++) {
    const from = queue[i]
    for (const [source, to] of props.modelValue.edges) if (source === from && to in indegree) {
      levels[to] = Math.max(levels[to], levels[from] + 1)
      if (--indegree[to] === 0) queue.push(to)
    }
  }
  for (let pass = 0; pass < props.modelValue.nodes.length; pass++) {
    let changed = false
    for (const [from, to] of props.modelValue.edges) if (from in levels && to in levels && levels[to] <= levels[from]) { levels[to] = Math.min(props.modelValue.nodes.length, levels[from] + 1); changed = true }
    if (!changed) break
  }
  const byLevel: Record<number, string[]> = {}
  props.modelValue.nodes.forEach(node => { (byLevel[levels[node.id]] ||= []).push(node.id) })
  const result: Record<string, { x: number; y: number }> = {}
  Object.entries(byLevel).forEach(([level, ids]) => ids.forEach((id, index) => { result[id] = { x: 48 + index * 270 + (ids.length === 1 ? 135 : 0), y: 34 + Number(level) * 170 } }))
  return result
}
watch(() => props.modelValue, () => {
  const computedPositions = autoPositions()
  positions.value = Object.fromEntries(props.modelValue.nodes.map(node => [node.id, node.position || positions.value[node.id] || computedPositions[node.id]]))
}, { immediate: true, deep: true })
function position(id: string) { return positions.value[id] || { x: 40, y: 40 } }
const width = computed(() => Math.max(700, ...Object.values(positions.value).map(p => p.x + 270)))
const height = computed(() => Math.max(440, ...Object.values(positions.value).map(p => p.y + 170)))
function step(id: string) { return props.runSteps.find(value => value.nodeId === id) }
function wirePath([from, to]: string[]) {
  if (!props.modelValue.nodes.some(node => node.id === from) || !props.modelValue.nodes.some(node => node.id === to)) return ''
  const a = position(from), b = position(to), startX = a.x + 113, startY = a.y + 132, endX = b.x + 113, endY = b.y
  const bend = Math.max(28, Math.abs(endY - startY) / 2)
  return `M ${startX} ${startY} C ${startX} ${startY + bend}, ${endX} ${endY - bend}, ${endX} ${endY}`
}
function edgeClass(edge: string[]) { return step(edge[0])?.status === 'COMPLETED' ? 'wire-completed' : '' }
function category(type: string) { return type.includes('RETRIEVE') ? 'RETRIEVAL' : type === 'LLM_GENERATE' ? 'GENERATION' : 'ORCHESTRATION' }
function update(nodes = props.modelValue.nodes, edges = props.modelValue.edges) { emit('update:modelValue', { nodes, edges }) }
function layout() { positions.value = autoPositions(); if (props.editable) update(props.modelValue.nodes.map(node => ({ ...node, position: positions.value[node.id] }))) }
function beginDrag(node: AiWorkflowNode, event: PointerEvent) {
  if (!props.editable || event.button !== 0) return
  const p = position(node.id); drag = { id: node.id, startX: event.clientX, startY: event.clientY, x: p.x, y: p.y, moved: false }
  ;(event.currentTarget as HTMLElement).setPointerCapture(event.pointerId)
}
function moveDrag(event: PointerEvent) { if (!drag) return; drag.moved = true; positions.value[drag.id] = { x: Math.max(10, Math.min(5600, drag.x + (event.clientX - drag.startX) / zoom.value)), y: Math.max(10, Math.min(5600, drag.y + (event.clientY - drag.startY) / zoom.value)) } }
function endDrag() { if (drag?.moved) update(props.modelValue.nodes.map(node => ({ ...node, position: position(node.id) }))); drag = null }
function finishLink(id: string) { if (linking.value && linking.value !== id && !props.modelValue.edges.some(edge => edge[0] === linking.value && edge[1] === id)) update(undefined, [...props.modelValue.edges, [linking.value, id]]); linking.value = '' }
function removeEdge() { update(undefined, props.modelValue.edges.filter((_, index) => index !== selectedEdge.value)); selectedEdge.value = -1 }
function removeNode(id: string) { update(props.modelValue.nodes.filter(node => node.id !== id), props.modelValue.edges.filter(edge => !edge.includes(id))); selectedEdge.value = -1 }
function addNode(type: string) { update([...props.modelValue.nodes, { id: type.toLowerCase() + '-' + Date.now().toString(36), type, position: { x: 430, y: 40 } }]); adding.value = '' }
</script>

<style scoped>
.flow-editor{container:ai-flow / inline-size;min-width:0;border:1px solid var(--ai-line,#e7e9e5);border-radius:8px;background:var(--ai-surface,white);overflow:hidden}.flow-tools,.flow-tools>div,.flow-tool-actions{display:flex;align-items:center;gap:10px}.flow-tools{justify-content:space-between;padding:14px 16px;border-bottom:1px solid var(--ai-line,#e7e9e5);flex-wrap:wrap}.flow-tools strong{font-size:14px}.canvas-badge{padding:4px 7px;border:1px solid var(--ai-line,#e7e9e5);background:var(--ai-rail,#f5f5f3);color:var(--ai-muted,#656c65);font:600 10px ui-monospace,monospace;border-radius:5px}.flow-hint{font-size:12px;color:var(--ai-muted,#747c73)}.flow-tool-actions .el-select{width:130px}.zoom-button{border:1px solid var(--ai-line,#e7e9e5);background:var(--ai-surface,white);border-radius:5px;width:27px;height:27px;cursor:pointer}.zoom-value{width:35px;text-align:center;color:var(--ai-muted,#747c73);font-size:12px}.flow-viewport{height:clamp(360px,calc(100dvh - 360px),720px);min-height:360px;overflow:auto;background-color:var(--ai-soft,#f8f9f7);background-image:radial-gradient(var(--ai-canvas-dot,#dce0d9) .8px,transparent .8px);background-size:18px 18px}.flow-scroll-size{position:relative;margin:auto}.flow-surface{position:relative;transform-origin:top left}.flow-wires{position:absolute;inset:0;overflow:visible;pointer-events:none}.wire{color:var(--ai-muted,#a8afa5)}.wire-line{fill:none;stroke:currentColor;stroke-width:2}.wire-hit{fill:none;stroke:transparent;stroke-width:18;pointer-events:stroke;cursor:pointer}.wire-completed{color:var(--ai-success,#348f77)}.wire.selected{color:var(--ai-warning,#be813a)}.wire.selected .wire-line{stroke-width:3}.canvas-node{position:absolute;width:226px;height:132px;box-sizing:border-box;background:var(--ai-surface,white);border:1px solid var(--ai-line,#dfe3dc);border-radius:7px;padding:13px 15px;box-shadow:0 2px 5px #262a2805;touch-action:none;user-select:none;cursor:grab}.canvas-node-top{display:flex;align-items:center;gap:9px}.canvas-node-icon{width:28px;height:28px;display:grid;place-items:center;background:var(--ai-soft,#f1f3ef);color:var(--ai-text,#656e61);border-radius:7px;font-size:16px}.node-category{font:600 9px ui-monospace,monospace;letter-spacing:1px;color:var(--ai-muted,#747c73);flex:1}.canvas-node-top>.el-icon{font-size:13px;color:var(--ai-warning,#a57839)}.canvas-node h4{font-size:14px;margin:8px 0 4px;color:var(--ai-ink,#262a28)}.canvas-node p{margin:0;color:var(--ai-muted,#747c73);font-size:11px}.node-runtime{display:flex;align-items:center;gap:6px;margin-top:9px;font-size:10px;color:var(--ai-muted,#747c73)}.node-runtime>span:nth-last-child(2){margin-left:auto}.node-state-dot{width:5px;height:5px;background:#b5c0b9;border-radius:50%}.flow-port{position:absolute;left:calc(50% - 5px);width:10px;height:10px;box-sizing:border-box;border:2px solid var(--ai-line,#9ca895);border-radius:50%;background:var(--ai-surface,white);cursor:crosshair;padding:0;z-index:2}.port-top{top:-6px}.port-bottom{bottom:-6px}.flow-port.target{border-color:var(--ai-success,#39a782);box-shadow:0 0 0 4px #39a78220}.flow-port.source{background:var(--ai-success,#148765)}.delete-node{border:0;background:none;color:var(--ai-muted,#97a39d);font-size:18px;cursor:pointer}.kind-rag_retrieve .canvas-node-icon{background:var(--ai-success-soft,#e1f4ed);color:var(--ai-success,#20886b)}.kind-graphrag_retrieve .canvas-node-icon{background:var(--ai-blue-soft,#e9effa);color:var(--ai-blue,#577fb5)}.kind-llm_generate .canvas-node-icon{background:var(--ai-warning-soft,#fbefdb);color:var(--ai-warning,#a97b31)}.kind-permission_guard .canvas-node-icon{background:var(--ai-warning-soft,#fff2e2);color:var(--ai-warning,#a87d3f)}.status-completed{border-color:var(--ai-success,#95c7b2)}.status-completed .node-state-dot{background:var(--ai-success,#209277)}.status-running{border-color:var(--ai-blue,#348dca);box-shadow:0 0 0 3px #348dca16}.status-running .node-state-dot{background:var(--ai-blue,#348dca)}.status-failed,.status-unavailable{border-color:var(--ai-line,#d8a29a)}.status-failed .node-state-dot,.status-unavailable .node-state-dot{background:var(--ai-danger,#c36d5a)}.status-empty .node-state-dot,.status-fallback .node-state-dot{background:var(--ai-warning,#c99b4f)}.flow-legend{display:flex;flex-wrap:wrap;gap:16px;padding:12px 16px;font-size:11px;color:var(--ai-muted,#747c73);border-top:1px solid var(--ai-line,#e7e9e5)}.flow-legend>span{display:flex;align-items:center;gap:5px}.flow-legend i{width:6px;height:6px;border-radius:50%;background:#b4c0b9}.flow-legend .legend-completed{background:var(--ai-success,#299377)}.flow-legend .legend-running{background:var(--ai-blue,#459aca)}.flow-legend .legend-empty{background:var(--ai-warning,#c69b55)}.flow-legend .legend-failed{background:var(--ai-danger,#c37966)}.flow-count{margin-left:auto}.connection-actions{display:flex;gap:10px;align-items:center;border-top:1px solid var(--ai-line,#e5ece8);padding:12px 16px;color:var(--ai-muted,#75867c);font-size:12px}.connection-actions>span{flex:1}@container ai-flow (max-width:700px){.flow-hint{display:none}.flow-tools{padding:10px}.flow-tools>div{flex-wrap:wrap}.flow-tool-actions{gap:6px}.flow-viewport{height:clamp(360px,calc(100dvh - 340px),560px)}.flow-count{width:100%;margin:0}.flow-tools strong{font-size:13px}}
</style>
