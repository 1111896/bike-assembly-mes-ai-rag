<template>
  <PageContainer title="AI 助手" description="基于当前用户可见的 MES 数据生成分析与排产建议。">
    <div class="ai-grid">
      <section class="ai-panel">
        <div class="panel-heading">
          <div>
            <h2>MES 数据问答</h2>
            <span>AI 只读当前权限范围内的数据，不会直接修改业务数据。</span>
          </div>
          <el-tag :type="wsConnected ? 'success' : 'warning'" size="small">
            {{ wsConnected ? '实时连接' : '等待连接' }}
          </el-tag>
        </div>

        <el-input
          v-model="question"
          type="textarea"
          :rows="5"
          maxlength="2000"
          show-word-limit
          placeholder="例如：过去 7 天哪些工序的质量异常最多？"
        />
        <div class="mode-row">
          <span class="muted">检索模式</span>
          <el-radio-group v-model="retrievalMode" size="small">
            <el-radio-button value="RAG">RAG</el-radio-button>
            <el-radio-button value="GRAPHRAG">GraphRAG</el-radio-button>
            <el-radio-button value="FUSED">融合</el-radio-button>
          </el-radio-group>
        </div>
        <div class="query-controls">
          <el-input-number v-model="days" :min="1" :max="30" />
          <span class="muted">统计天数</span>
          <el-button type="primary" :loading="querying" @click="ask">
            <el-icon><Promotion /></el-icon>
            发送问题
          </el-button>
          <el-button :loading="streaming" @click="startStream">
            <el-icon><VideoPlay /></el-icon>
            流式回答
          </el-button>
        </div>
        <div class="knowledge-toolbar">
          <span class="muted">
            知识库：{{ knowledge?.vectorStoreStatus === 'ENABLED' ? 'PGVector 已启用' : '未配置向量库' }}
            <template v-if="knowledge">（{{ knowledge.indexedFiles ?? knowledge.scannedFiles }} 个已索引文档，{{ knowledge.chunksTotal }} 个 chunk）</template>
          </span>
          <el-button
            size="small"
            :loading="indexingKnowledge"
            v-permission="'admin:ai:knowledge-manage'"
            @click="indexKnowledge"
          >
            <el-icon><Refresh /></el-icon>
            索引知识库
          </el-button>
        </div>
        <div v-if="knowledge?.failures?.length" class="knowledge-errors">
          {{ knowledge.failures.join('；') }}
        </div>
        <div v-if="knowledge?.message" class="knowledge-status">
          {{ knowledge.message }}
          <template v-if="knowledge.lastTaskStatus">（最近任务：{{ knowledge.lastTaskStatus }}）</template>
        </div>
        <div v-if="knowledgeTask && ['QUEUED', 'RUNNING'].includes(knowledgeTask.status)" class="knowledge-errors">
          索引任务{{ knowledgeTask.status === 'RUNNING' ? '执行中' : '排队中' }}：
          {{ knowledgeTask.chunksIndexed }} / {{ knowledgeTask.chunksTotal || '-' }} 个 chunk
        </div>

        <div v-if="answer || streamContent" class="answer-box">
          <div class="answer-label">回答</div>
          <pre>{{ streamContent || answer }}</pre>
          <div v-if="sources.length" class="source-line">依据：{{ sources.join('、') }}</div>
          <div v-if="streamModel || streamDataTimeRange || streamFallback" class="source-line">
            <span v-if="streamModel">模型：{{ streamModel }}</span>
            <span v-if="streamDataTimeRange">；数据时间：{{ streamDataTimeRange }}</span>
            <span v-if="streamFallback">；本次使用 MES 本地回退</span>
          </div>
          <section v-if="graphNodes.length" class="graph-result">
            <div class="graph-heading">
              <strong>命中知识图谱</strong>
              <span>{{ graphNodes.length }} 个实体 · {{ graphEdges.length }} 条关系</span>
            </div>
            <div ref="graphElement" class="graph-canvas" />
          </section>
        </div>
        <el-empty v-else description="提交问题后，回答会显示在这里" :image-size="90" />
      </section>

      <section class="ai-panel">
        <div class="panel-heading">
          <div>
            <h2>排产建议</h2>
            <span>建议需要人工确认，首期不会自动修改工单或库存。</span>
          </div>
          <el-button type="success" :loading="planning" @click="createPlan">
            生成建议
          </el-button>
        </div>

        <el-input
          v-model="planQuestion"
          type="textarea"
          :rows="5"
          maxlength="2000"
          show-word-limit
          placeholder="例如：结合设备状态和待处理工单，给出明日排产优先级。"
        />

        <div v-if="plan" class="plan-result">
          <div class="plan-meta">
            <el-tag>{{ plan.status }}</el-tag>
            <el-tag :type="plan.riskLevel === '高' ? 'danger' : plan.riskLevel === '中' ? 'warning' : 'success'">
              风险：{{ plan.riskLevel }}
            </el-tag>
          </div>
          <p>{{ plan.summary || '暂无建议摘要' }}</p>
          <div v-if="plan.priorityOrder?.length" class="plan-list">
            <strong>建议顺序</strong>
            <span v-for="item in plan.priorityOrder" :key="`priority-${item}`">· {{ item }}</span>
          </div>
          <div v-if="plan.affectedOrders?.length" class="plan-list">
            <strong>影响工单</strong>
            <span v-for="item in plan.affectedOrders" :key="`order-${item}`">· {{ item }}</span>
          </div>
          <div v-if="plan.resourceConstraints?.length" class="plan-list">
            <strong>设备/工位约束</strong>
            <span v-for="item in plan.resourceConstraints" :key="`resource-${item}`">· {{ item }}</span>
          </div>
          <div v-if="plan.materialConstraints?.length" class="plan-list">
            <strong>物料约束</strong>
            <span v-for="item in plan.materialConstraints" :key="`material-${item}`">· {{ item }}</span>
          </div>
          <div v-if="plan.constraints?.length" class="plan-list">
            <strong>约束</strong>
            <span v-for="item in plan.constraints" :key="item">· {{ item }}</span>
          </div>
          <div v-if="plan.riskBasis" class="plan-list"><strong>风险依据</strong><span>{{ plan.riskBasis }}</span></div>
          <div v-if="plan.dataTimeRange" class="plan-list"><strong>数据时间</strong><span>{{ plan.dataTimeRange }}</span></div>
          <el-button
            v-if="plan.status === 'PENDING_CONFIRMATION'"
            type="warning"
            :loading="confirming"
            v-permission="'admin:ai:plan-confirm'"
            @click="confirmPlan"
          >
            确认建议并留存草稿
          </el-button>
        </div>
        <el-empty v-else description="生成排产建议后显示风险和约束" :image-size="90" />
      </section>
    </div>

    <section class="ai-panel file-manager">
      <div class="panel-heading">
        <div>
          <h2>知识文件</h2>
          <span>公共资料对所有用户开放；私有资料仅当前账号可访问。</span>
        </div>
        <div class="file-toolbar">
          <el-select v-if="canManagePublic" v-model="uploadScope" size="small" style="width: 130px">
            <el-option label="个人私有" value="PRIVATE" />
            <el-option label="系统公共" value="PUBLIC" />
          </el-select>
          <input
            ref="fileInput"
            class="file-input"
            type="file"
            accept=".md,.txt,.pdf,.docx,.xlsx,.pptx"
            @change="handleFileSelected"
          />
          <el-button :loading="fileBusy" @click="chooseFile">
            <el-icon><Upload /></el-icon>
            {{ replaceDocumentId ? '选择替换文件' : '上传文件' }}
          </el-button>
          <el-button :loading="filesLoading" circle aria-label="刷新文件列表" @click="refreshFiles">
            <el-icon><Refresh /></el-icon>
          </el-button>
        </div>
      </div>
      <el-table :data="knowledgeFiles" v-loading="filesLoading" size="small" empty-text="暂无知识文件">
        <el-table-column prop="name" label="文件名" min-width="220" show-overflow-tooltip />
        <el-table-column label="范围" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.scope === 'PUBLIC' ? 'success' : 'info'">
              {{ row.scope === 'PUBLIC' ? '公共' : '个人' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="索引状态" width="110">
          <template #default="{ row }">
            <el-tag size="small" :type="row.indexStatus === 'INDEXED' ? 'success' : row.indexStatus === 'FAILED' ? 'danger' : 'warning'">
              {{ row.indexStatus }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="大小" width="100">
          <template #default="{ row }">{{ formatFileSize(row.size) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link aria-label="下载文件" @click="downloadFile(row)">
              <el-icon><Download /></el-icon>
            </el-button>
            <el-button
              v-if="row.scope === 'PRIVATE' || canManagePublic"
              link
              title="替换文件"
              aria-label="替换文件"
              @click="replaceFile(row.documentId)"
            >
              <el-icon><Edit /></el-icon>
            </el-button>
            <el-button
              v-if="row.scope === 'PRIVATE' || canManagePublic"
              link
              type="danger"
              title="删除文件"
              aria-label="删除文件"
              @click="removeFile(row.documentId)"
            >
              <el-icon><Delete /></el-icon>
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </section>
  </PageContainer>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Download, Edit, Promotion, Refresh, Upload, VideoPlay } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import PageContainer from '@/components/PageContainer.vue'
import {
  confirmPlan as _confirmPlan,
  createPlan as _createPlan,
  getAiStreamStatus,
  getAiKnowledgeStatus,
  getAiKnowledgeTask,
  indexAiKnowledge,
  listAiKnowledgeFiles,
  uploadAiKnowledgeFile,
  replaceAiKnowledgeFile,
  deleteAiKnowledgeFile,
  downloadAiKnowledgeFile,
  queryAi,
  startAiStream,
  type AiPlanSuggestion,
  type AiKnowledgeIndexResult,
  type AiKnowledgeTask,
  type AiKnowledgeFile,
  type AiRetrievalMode,
  type KnowledgeGraphEdge,
  type KnowledgeGraphNode,
} from '@/api/ai'
import { useWebSocket, type AiWsMessage } from '@/utils/useWebSocket'
import { useUserStore } from '@/stores/user'

const ws = useWebSocket()
const wsConnected = ref(false)
const question = ref('')
const planQuestion = ref('')
const days = ref(7)
const retrievalMode = ref<AiRetrievalMode>('RAG')
const querying = ref(false)
const streaming = ref(false)
const planning = ref(false)
const confirming = ref(false)
const answer = ref('')
const streamContent = ref('')
const sources = ref<string[]>([])
const graphNodes = ref<KnowledgeGraphNode[]>([])
const graphEdges = ref<KnowledgeGraphEdge[]>([])
const graphElement = ref<HTMLElement>()
const streamModel = ref('')
const streamFallback = ref(false)
const streamDataTimeRange = ref('')
const knowledge = ref<AiKnowledgeIndexResult | null>(null)
const knowledgeTask = ref<AiKnowledgeTask | null>(null)
const indexingKnowledge = ref(false)
const REQUEST_KEY = 'ai-stream-request'
const SESSION_KEY = 'ai-stream-session'
const currentRequestId = ref(sessionStorage.getItem(REQUEST_KEY) || '')
const sessionId = sessionStorage.getItem(SESSION_KEY) || `ai-${crypto.randomUUID?.() ?? Date.now()}`
const plan = ref<AiPlanSuggestion | null>(null)
const knowledgeFiles = ref<AiKnowledgeFile[]>([])
const filesLoading = ref(false)
const fileBusy = ref(false)
const uploadScope = ref<'PUBLIC' | 'PRIVATE'>('PRIVATE')
const fileInput = ref<HTMLInputElement>()
const replaceDocumentId = ref<number | null>(null)
const userStore = useUserStore()
const canManagePublic = computed(() => userStore.permissions.includes('*:*:*')
  || userStore.permissions.includes('admin:ai:knowledge-manage'))
const lastSeq = ref(0)
let stopAiListener: (() => void) | null = null
let stopConnectionListener: (() => void) | null = null
let graphChart: echarts.ECharts | null = null
let graphResizeObserver: ResizeObserver | null = null

onMounted(() => {
  sessionStorage.setItem(SESSION_KEY, sessionId)
  ws.connect()
  stopConnectionListener = ws.onWsConnectionChange(value => {
    wsConnected.value = value
    if (value && currentRequestId.value) void recoverStream()
  })
  stopAiListener = ws.onAiMessage(handleAiMessage)
  if (currentRequestId.value) void recoverStream()
  void refreshKnowledge()
  void refreshFiles()
})

onBeforeUnmount(() => {
  stopAiListener?.()
  stopConnectionListener?.()
  graphResizeObserver?.disconnect()
  graphChart?.dispose()
})

watch([graphNodes, graphEdges], () => { void renderGraph() }, { deep: true })

function handleAiMessage(message: AiWsMessage) {
  if (message.data.sessionId && message.data.sessionId !== sessionId) return
  wsConnected.value = true
  if (message.eventType === 'AI_REQUEST_ACCEPTED') {
    currentRequestId.value = String(message.data.requestId || '')
    sessionStorage.setItem(REQUEST_KEY, currentRequestId.value)
  } else if (message.eventType === 'AI_DELTA') {
    const seq = Number(message.data.seq || 0)
    if (seq && seq <= lastSeq.value) return
    if (seq) lastSeq.value = seq
    streaming.value = true
    streamContent.value += String(message.data.delta || '')
    sources.value = message.data.sources || sources.value
    if (Array.isArray(message.data.graphNodes)) graphNodes.value = message.data.graphNodes as KnowledgeGraphNode[]
    if (Array.isArray(message.data.graphEdges)) graphEdges.value = message.data.graphEdges as KnowledgeGraphEdge[]
    streamFallback.value = Boolean(message.data.fallback ?? streamFallback.value)
    streamModel.value = String(message.data.model || streamModel.value)
    streamDataTimeRange.value = String(message.data.dataTimeRange || streamDataTimeRange.value)
  } else if (message.eventType === 'AI_COMPLETED') {
    streaming.value = false
    sources.value = message.data.sources || sources.value
    if (Array.isArray(message.data.graphNodes)) graphNodes.value = message.data.graphNodes as KnowledgeGraphNode[]
    if (Array.isArray(message.data.graphEdges)) graphEdges.value = message.data.graphEdges as KnowledgeGraphEdge[]
    streamFallback.value = Boolean(message.data.fallback)
    streamModel.value = String(message.data.model || streamModel.value)
    streamDataTimeRange.value = String(message.data.dataTimeRange || streamDataTimeRange.value)
    sessionStorage.removeItem(REQUEST_KEY)
  } else if (message.eventType === 'AI_ERROR') {
    streaming.value = false
    sessionStorage.removeItem(REQUEST_KEY)
    ElMessage.error(String(message.data.message || 'AI 请求失败'))
  } else if (message.eventType === 'AI_PLAN_READY') {
    ElMessage.success(`排产建议已生成：${String(message.data.planId || '')}`)
  }
}

async function refreshKnowledge() {
  try {
    knowledge.value = await getAiKnowledgeStatus()
  } catch { /* 权限或后端旧版本不支持时不影响问答 */ }
}

async function refreshFiles() {
  filesLoading.value = true
  try {
    knowledgeFiles.value = await listAiKnowledgeFiles()
  } catch { /* Permission errors do not block AI queries. */ }
  finally { filesLoading.value = false }
}

async function indexKnowledge() {
  indexingKnowledge.value = true
  try {
    knowledgeTask.value = await indexAiKnowledge()
    ElMessage.success('知识库索引任务已提交')
    await pollKnowledgeTask(knowledgeTask.value.taskId)
  } finally {
    indexingKnowledge.value = false
  }
}

async function pollKnowledgeTask(taskId: string) {
  for (let i = 0; i < 60; i += 1) {
    await new Promise(resolve => window.setTimeout(resolve, 1000))
    knowledgeTask.value = await getAiKnowledgeTask(taskId)
    if (knowledgeTask.value.status === 'COMPLETED' || knowledgeTask.value.status === 'FAILED') {
      await refreshKnowledge()
      if (knowledgeTask.value.status === 'FAILED') {
        ElMessage.error(knowledgeTask.value.message || '知识库索引失败')
      } else {
        ElMessage.success('知识库索引完成')
      }
      return
    }
  }
}

async function ask() {
  if (!question.value.trim()) return ElMessage.warning('请输入问题')
  querying.value = true
  try {
    const result = await queryAi({
      question: question.value.trim(),
      days: days.value,
      sessionId,
      retrievalMode: retrievalMode.value
    })
    answer.value = result.answer || result.message || ''
    sources.value = result.sources || []
    graphNodes.value = result.graphNodes || []
    graphEdges.value = result.graphEdges || []
  } finally {
    querying.value = false
  }
}

async function startStream() {
  if (!question.value.trim()) return ElMessage.warning('请输入问题')
  streaming.value = true
  streamContent.value = ''
  graphNodes.value = []
  graphEdges.value = []
  lastSeq.value = 0
  currentRequestId.value = ''
  const result = await startAiStream({
    question: question.value.trim(),
    days: days.value,
    sessionId,
    retrievalMode: retrievalMode.value
  })
  currentRequestId.value = result.requestId
  sessionStorage.setItem(REQUEST_KEY, result.requestId)
  window.setTimeout(() => { void recoverStream() }, 1200)
}

async function recoverStream() {
  if (!currentRequestId.value) return
  try {
    const status = await getAiStreamStatus(currentRequestId.value)
    streamContent.value = status.content || streamContent.value
    lastSeq.value = status.sequence || lastSeq.value
    sources.value = status.sources || sources.value
    graphNodes.value = status.graphNodes || graphNodes.value
    graphEdges.value = status.graphEdges || graphEdges.value
    streamFallback.value = Boolean(status.fallback)
    streamModel.value = status.model || streamModel.value
    streamDataTimeRange.value = status.dataTimeRange || streamDataTimeRange.value
    streaming.value = status.status === 'ACCEPTED' || status.status === 'STREAMING'
    if (status.status === 'COMPLETED' || status.status === 'FAILED' || status.status === 'CANCELLED') {
      sessionStorage.removeItem(REQUEST_KEY)
      if (status.status === 'FAILED' && status.message) ElMessage.error(status.message)
    }
  } catch { /* 状态可能已过期，保留当前页面内容 */ }
}

async function createPlan() {
  if (!planQuestion.value.trim()) return ElMessage.warning('请输入排产问题')
  planning.value = true
  try {
    plan.value = await _createPlan({
      question: planQuestion.value.trim(),
      days: days.value,
      sessionId
    })
  } finally {
    planning.value = false
  }
}

async function confirmPlan() {
  if (!plan.value) return
  confirming.value = true
  try {
    plan.value = await _confirmPlan(plan.value.planId)
    ElMessage.success('建议已确认并留存草稿，未自动修改业务数据')
  } finally {
    confirming.value = false
  }
}

function chooseFile() {
  fileInput.value?.click()
}

function replaceFile(documentId: number) {
  replaceDocumentId.value = documentId
  chooseFile()
}

async function handleFileSelected(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  fileBusy.value = true
  try {
    if (replaceDocumentId.value) {
      await replaceAiKnowledgeFile(replaceDocumentId.value, file)
      ElMessage.success('知识文件已更新并重新索引')
    } else {
      await uploadAiKnowledgeFile(file, uploadScope.value)
      ElMessage.success('知识文件已上传并开始索引')
    }
    await refreshFiles()
  } finally {
    fileBusy.value = false
    replaceDocumentId.value = null
    input.value = ''
  }
}

async function removeFile(documentId: number) {
  try {
    await ElMessageBox.confirm('删除后会同步清理文档、向量和图谱索引。', '删除知识文件', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
  } catch { return }
  await deleteAiKnowledgeFile(documentId)
  ElMessage.success('知识文件已删除')
  await refreshFiles()
}

async function downloadFile(file: AiKnowledgeFile) {
  const response = await downloadAiKnowledgeFile(file.documentId)
  const url = URL.createObjectURL(response.data)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = file.name
  anchor.click()
  URL.revokeObjectURL(url)
}

function formatFileSize(size?: number) {
  if (size == null) return '-'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
}

async function renderGraph() {
  await nextTick()
  const element = graphElement.value
  if (!element || graphNodes.value.length === 0) {
    graphResizeObserver?.disconnect()
    graphChart?.dispose()
    graphChart = null
    graphResizeObserver = null
    return
  }
  if (!graphChart) {
    graphChart = echarts.init(element)
    graphResizeObserver = new ResizeObserver(() => graphChart?.resize())
    graphResizeObserver.observe(element)
  }
  const categories = [...new Set(graphNodes.value.map(node => node.type))]
  const colors = ['#138A72', '#3977B8', '#D27A36', '#B64B58', '#6E65A8']
  graphChart.setOption({
    animationDuration: 250,
    tooltip: { trigger: 'item' },
    legend: [{ data: categories, bottom: 0 }],
    series: [{
      type: 'graph',
      layout: 'force',
      roam: true,
      draggable: true,
      data: graphNodes.value.map(node => {
        const category = categories.indexOf(node.type)
        return {
          id: node.id,
          name: node.name,
          category,
          symbolSize: 38,
          itemStyle: { color: colors[category % colors.length] },
          label: { show: true, position: 'right' },
          source: node.source
        }
      }),
      categories: categories.map(name => ({ name })),
      links: graphEdges.value.map(edge => ({
        source: edge.source,
        target: edge.target,
        type: edge.type,
        name: edge.type,
        documentSource: edge.documentSource
      })),
      force: { repulsion: 220, edgeLength: 110 },
      edgeSymbol: ['none', 'arrow'],
      edgeSymbolSize: 8,
      edgeLabel: { show: true, formatter: (params: any) => params.data.type || '' },
      lineStyle: { color: '#94a3b8', width: 1.5, curveness: 0.12 }
    }]
  })
}
</script>

<style scoped>
.ai-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.ai-panel {
  min-width: 0;
  padding: 20px;
  background: var(--mes-bg-card, #fff);
  border: 1px solid var(--mes-border-color, #e5e7eb);
  border-radius: 8px;
}

.panel-heading,
.query-controls,
.plan-meta {
  display: flex;
  align-items: center;
  gap: 10px;
}

.panel-heading {
  justify-content: space-between;
  margin-bottom: 16px;
}

.panel-heading h2 {
  margin: 0 0 4px;
  font-size: 18px;
}

.panel-heading span,
.muted {
  color: var(--mes-text-secondary, #6b7280);
  font-size: 13px;
}

.query-controls {
  margin-top: 14px;
  flex-wrap: wrap;
}

.knowledge-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid var(--mes-border-color, #e5e7eb);
}

.knowledge-errors {
  margin-top: 8px;
  color: var(--el-color-danger);
  font-size: 12px;
  line-height: 1.5;
  word-break: break-word;
}

.knowledge-status {
  margin-top: 8px;
  color: var(--mes-text-secondary, #6b7280);
  font-size: 12px;
  line-height: 1.5;
}

.mode-row {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 12px;
}

.answer-box,
.plan-result {
  margin-top: 18px;
  padding: 16px;
  border-top: 1px solid var(--mes-border-color, #e5e7eb);
}

.answer-label {
  margin-bottom: 8px;
  font-weight: 600;
}

pre {
  margin: 0;
  white-space: pre-wrap;
  word-break: break-word;
  font: inherit;
  line-height: 1.7;
}

.source-line {
  margin-top: 12px;
  color: var(--mes-text-secondary, #6b7280);
  font-size: 12px;
}

.graph-result {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--mes-border-color, #e5e7eb);
}

.graph-heading {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 8px;
}

.graph-heading span {
  color: var(--mes-text-secondary, #6b7280);
  font-size: 12px;
}

.graph-canvas {
  width: 100%;
  height: 320px;
}

.file-manager {
  margin-top: 16px;
}

.file-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
}

.file-input {
  display: none;
}

.plan-result p {
  line-height: 1.7;
}

.plan-list {
  display: grid;
  gap: 6px;
  margin: 14px 0;
  color: var(--mes-text-secondary, #6b7280);
  font-size: 13px;
}

@media (max-width: 900px) {
  .ai-grid {
    grid-template-columns: 1fr;
  }

  .panel-heading,
  .file-toolbar {
    align-items: flex-start;
    flex-wrap: wrap;
  }
}
</style>
