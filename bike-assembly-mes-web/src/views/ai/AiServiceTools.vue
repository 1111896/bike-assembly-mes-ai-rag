<template>
  <div class="legacy-tools">
    <section class="ai-panel file-manager">
      <div class="panel-heading">
        <div>
          <h2>模型服务</h2>
          <span>本地 Embedding + 本地私有问答 / 云端公共问答</span>
        </div>
        <div class="model-actions">
          <el-button
            size="small"
            v-permission="'admin:ai:knowledge-manage'"
            :loading="embeddingTestLoading"
            :disabled="!modelStatus"
            @click="testEmbedding"
          >测试 Embedding</el-button>
          <el-button
            size="small"
            v-permission="'admin:ai:knowledge-manage'"
            :loading="llmTestLoading"
            :disabled="!modelStatus?.cloudConfigured"
            @click="testLlm"
          >测试 LLM API</el-button>
          <LlmSettingsDialog v-if="userStore.permissions.includes('*:*:*')" @saved="refreshModels" />
          <el-button circle aria-label="刷新模型状态" :loading="modelLoading" @click="refreshModels">
            <el-icon><Refresh /></el-icon>
          </el-button>
        </div>
      </div>
      <div class="model-selection">
        <span>本地 Embedding：</span>
        <strong>{{ modelStatus?.embeddingModel || '加载配置中' }}</strong>
        <el-tag :type="modelLoading ? 'info' : modelStatus?.available ? 'success' : 'danger'" size="small">
          {{ modelLoading ? '检查中' : modelStatus?.available ? '服务就绪' : '服务不可用' }}
        </el-tag>
        <span class="muted">{{ modelStatus?.message || '正在检查本地 Embedding 服务' }}</span>
      </div>
      <div class="model-selection">
        LLM API 模型：<strong>{{ modelStatus?.cloudModel || '未配置' }}</strong>
        <el-tag :type="modelStatus?.cloudConfigured ? 'success' : 'info'" size="small">
          {{ modelStatus?.cloudConfigured ? '权限内 MES 汇总 + 公共资料可用' : '云端未配置' }}
        </el-tag>
      </div>
    </section>

    <section class="ai-panel readiness-panel">
      <div class="panel-heading"><div><h2>AI 服务就绪中心</h2><span>区分配置状态与实际连通性，方便演示前验收。</span></div>
        <el-button circle aria-label="刷新就绪状态" :loading="modelLoading" @click="refreshModels"><el-icon><Refresh /></el-icon></el-button>
      </div>
      <div class="readiness-grid">
        <div><strong>本地 Embedding</strong><span>{{ modelStatus?.embeddingModel || '未配置' }} · {{ modelStatus?.embeddingDimensions || '-' }} 维</span><el-tag :type="modelStatus?.available ? 'success' : 'danger'">{{ modelStatus?.available ? '可连接' : '不可用' }}</el-tag></div>
        <div><strong>本地聊天模型</strong><span>{{ modelStatus?.localChatModel || '未配置' }}</span><el-tag :type="modelStatus?.localChatAvailable ? 'success' : modelStatus?.localChatConfigured ? 'warning' : 'info'">{{ modelStatus?.localChatAvailable ? '可连接' : modelStatus?.localChatConfigured ? '尚未测试' : '未配置' }}</el-tag><small>{{ modelStatus?.localChatMessage || '私有资料仅发送至本地模型' }}</small></div>
        <div><strong>PGVector</strong><span>{{ modelStatus?.pgvectorDocumentCount || 0 }} 个文档 · {{ modelStatus?.pgvectorChunkCount || 0 }} 个 chunk</span><el-tag :type="modelStatus?.pgvectorAvailable ? 'success' : 'danger'">{{ modelStatus?.pgvectorAvailable ? '已连接' : '未就绪' }}</el-tag><small>{{ modelStatus?.pgvectorMessage || '' }}</small></div>
        <div><strong>Neo4j</strong><span>{{ modelStatus?.neo4jEntityCount || 0 }} 个实体 · {{ modelStatus?.neo4jRelationCount || 0 }} 条关系</span><el-tag :type="modelStatus?.neo4jAvailable ? 'success' : modelStatus?.neo4jEnabled ? 'warning' : 'info'">{{ modelStatus?.neo4jAvailable ? '已连接' : modelStatus?.neo4jEnabled ? '不可用' : '未启用' }}</el-tag><small>{{ modelStatus?.neo4jMessage || '' }}</small></div>
        <div><strong>云端模型</strong><span>{{ modelStatus?.cloudModel || '未配置' }}</span><el-tag :type="modelStatus?.cloudConfigured ? 'success' : 'info'">{{ modelStatus?.cloudConfigured ? '仅公共知识' : '未配置' }}</el-tag></div>
      </div>
      <div class="readiness-actions"><el-button size="small" v-permission="'admin:ai:knowledge-manage'" :loading="localChatTestLoading" :disabled="!modelStatus?.localChatConfigured" @click="testLocalChat">测试本地模型</el-button><span class="muted">本地模型测试只发送固定探测文本，不包含知识库内容。</span></div>
    </section>
    <section class="ai-panel graph-demo-panel">
      <div class="panel-heading"><div><h2>GraphRAG 验收演示</h2><span>导入工艺样例、索引、审核本次关系，再对比三种检索模式。</span></div><el-button type="primary" :loading="graphDemoRunning" :disabled="!canManagePublic" @click="runGraphDemo">{{ graphDemoRunning ? graphDemoStage : '运行闭环演示' }}</el-button></div>
      <el-alert v-if="!canManagePublic" title="需要知识库管理权限才能审核图谱关系并运行演示。" type="info" :closable="false" />
      <el-table v-if="graphDemoResults.length" :data="graphDemoResults" size="small"><el-table-column prop="mode" label="模式" width="110"/><el-table-column prop="model" label="模型" width="140"/><el-table-column prop="sourceCount" label="来源" width="80"/><el-table-column prop="relationCount" label="关系" width="80"/><el-table-column prop="durationMs" label="耗时" width="100"><template #default="{ row }">{{ row.durationMs }} ms</template></el-table-column><el-table-column prop="answer" label="回答摘要" min-width="260" show-overflow-tooltip/></el-table>
    </section>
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
        <div class="mode-row" aria-label="示例问题">
          <el-button v-for="example in demoQuestions" :key="example.label" size="small"
            @click="question = example.question">{{ example.label }}</el-button>
        </div>
        <div class="mode-row">
          <span class="muted">检索模式</span>
          <el-radio-group v-model="retrievalMode" size="small">
            <el-radio-button value="RAG">RAG</el-radio-button>
            <el-radio-button value="GRAPHRAG">GraphRAG</el-radio-button>
            <el-radio-button value="FUSED">融合</el-radio-button>
          </el-radio-group>
        </div>
        <div class="mode-row">
          <span class="muted">回答方式</span>
          <el-radio-group v-model="aiProvider" size="small" @change="providerTouched = true">
            <el-radio-button value="LOCAL">本地模型 / 摘要</el-radio-button>
            <el-radio-button value="CLOUD" :disabled="!modelStatus?.cloudConfigured">LLM API</el-radio-button>
          </el-radio-group>
          <span v-if="aiProvider === 'LOCAL'" class="muted">优先使用本地聊天模型回答；未配置时回退规则摘要，私有资料不会发送到云端</span>
          <span v-if="aiProvider === 'CLOUD'" class="muted">云端处理当前权限内的 MES 汇总、公共文档和公开图谱；个人私有知识或图谱命中时会拦截</span>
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
          <el-button
            v-if="knowledge?.lastTaskStatus === 'FAILED' && knowledge.lastTaskId"
            link
            type="warning"
            size="small"
            v-permission="'admin:ai:knowledge-manage'"
            @click="retryKnowledge(knowledge.lastTaskId)"
          >
            重试索引
          </el-button>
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
            <span v-if="streamFallback">；本次使用本地规则摘要</span>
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
            <span>由 LLM API 生成；需人工确认，首期不会自动修改工单或库存。</span>
          </div>
          <el-button type="success" :loading="planning" :disabled="!modelStatus?.cloudConfigured" @click="createPlan">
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
          <h2>知识图谱</h2>
          <span>按当前账号可见范围检索实体关系，并查看关系来源。</span>
        </div>
      </div>
      <div class="graph-search-row">
        <el-input v-model="graphQuery" maxlength="120" placeholder="输入工序、物料、设备或缺陷名称" @keyup.enter="searchGraph" />
        <el-button type="primary" :loading="graphSearching" @click="searchGraph">查询关系</el-button>
      </div>
      <el-alert
        v-if="graphSearched && ['DISABLED', 'UNAVAILABLE', 'ERROR'].includes(graphSearchStatus)"
        :title="graphSearchMessage"
        type="error"
        show-icon
        :closable="false"
      />
      <div v-if="exploreGraphNodes.length" class="graph-result">
        <div class="graph-heading">
          <strong>{{ exploreGraphNodes.length }} 个实体 · {{ exploreGraphEdges.length }} 条关系</strong>
          <span>{{ exploreGraphSources.join('、') }}</span>
        </div>
        <div ref="exploreGraphElement" class="graph-canvas" />
      </div>
      <el-empty
        v-else-if="graphSearched"
        :description="graphSearchMessage || '当前权限范围内没有匹配关系'"
        :image-size="72"
      />
      <div v-if="canManagePublic" class="graph-review">
        <div class="graph-heading">
          <strong>待审核关系</strong>
          <span>{{ graphReviewQueue.length }} 条</span>
          <el-button circle aria-label="刷新待审核关系" :loading="reviewQueueLoading" @click="refreshGraphReviewQueue">
            <el-icon><Refresh /></el-icon>
          </el-button>
        </div>
        <el-table
          :data="graphReviewQueue"
          v-loading="reviewQueueLoading"
          size="small"
          :empty-text="graphReviewLoadError ? '读取失败，当前不能确认待审核关系数量' : '没有待审核关系'"
        >
          <el-table-column label="关系" min-width="220">
            <template #default="{ row }">
              {{ row.sourceName }} -[{{ row.type }}]-&gt; {{ row.targetName }}
            </template>
          </el-table-column>
          <el-table-column prop="evidence" label="原文依据" min-width="240" show-overflow-tooltip />
          <el-table-column prop="documentSource" label="来源" min-width="160" show-overflow-tooltip />
          <el-table-column label="操作" width="140" fixed="right">
            <template #default="{ row }">
              <el-button link type="success" title="审核通过" aria-label="审核通过" @click="reviewGraph(row, 'APPROVED')">通过</el-button>
              <el-button link type="danger" title="驳回关系" aria-label="驳回关系" @click="reviewGraph(row, 'REJECTED')">驳回</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>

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
          <el-table-column label="索引错误" min-width="180" show-overflow-tooltip><template #default="{ row }">{{ row.errorMessage || '—' }}</template></el-table-column>
        <el-table-column label="大小" width="100">
          <template #default="{ row }">{{ formatFileSize(row.size) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link aria-label="下载文件" @click="downloadFile(row)">
              <el-icon><Download /></el-icon>
            </el-button>
            <el-button v-if="row.indexStatus === 'FAILED'" link type="warning" aria-label="重试索引" title="重试索引" @click="retryFileIndex(row.documentId)"><el-icon><Refresh /></el-icon></el-button>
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
  </div>
</template>

<script setup lang="ts">
import { useAiTheme } from '@/composables/useAiTheme'
import { graphAppearance } from './graphTheme'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Download, Edit, Promotion, Refresh, Upload, VideoPlay } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import LlmSettingsDialog from './LlmSettingsDialog.vue'
import {
  confirmPlan as _confirmPlan,
  createPlan as _createPlan,
  getAiStreamStatus,
  getAiKnowledgeStatus,
  getAiKnowledgeTask,
  indexAiKnowledge,
  retryAiKnowledgeTask,
  listAiKnowledgeFiles,
  uploadAiKnowledgeFile,
  replaceAiKnowledgeFile,
  retryAiKnowledgeFile,
  deleteAiKnowledgeFile,
  downloadAiKnowledgeFile,
  getAiModels,
  testAiEmbedding,
  testAiLlm,
  testAiLocalChat,
  searchAiGraph,
  getAiGraphReviewQueue,
  reviewAiGraphRelation,
  queryAi,
  startAiStream,
  type AiPlanSuggestion,
  type AiKnowledgeIndexResult,
  type AiKnowledgeTask,
  type AiKnowledgeFile,
  type AiModelStatus,
  type AiRetrievalMode,
  type KnowledgeGraphEdge,
  type KnowledgeGraphNode,
} from '@/api/ai'
import { useWebSocket, type AiWsMessage } from '@/utils/useWebSocket'
import { useUserStore } from '@/stores/user'

const ws = useWebSocket()
const wsConnected = ref(false)
const question = ref('')
const demoQuestions = [
  { label: '工单进度', question: '过去 7 天的工单进度和逾期情况如何？' },
  { label: '库存预警', question: '当前有哪些物料库存低于预警线？' },
  { label: '知识检索', question: 'BOM 在工艺与生产流程中如何使用？' }
]
const planQuestion = ref('')
const days = ref(7)
const retrievalMode = ref<AiRetrievalMode>('RAG')
const aiProvider = ref<'LOCAL' | 'CLOUD'>('LOCAL')
const providerTouched = ref(false)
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
const modelStatus = ref<AiModelStatus | null>(null)
const modelLoading = ref(false)
const embeddingTestLoading = ref(false)
const llmTestLoading = ref(false)
const localChatTestLoading = ref(false)
const graphDemoRunning = ref(false)
const graphDemoStage = ref('准备中')
const graphDemoResults = ref<Array<{ mode: string; model: string; sourceCount: number; relationCount: number; durationMs: number; answer: string }>>([])
const graphQuery = ref('')
const graphSearching = ref(false)
const graphSearched = ref(false)
const graphSearchStatus = ref('EMPTY')
const graphSearchMessage = ref('')
const exploreGraphNodes = ref<KnowledgeGraphNode[]>([])
const exploreGraphEdges = ref<KnowledgeGraphEdge[]>([])
const exploreGraphSources = ref<string[]>([])
const exploreGraphElement = ref<HTMLElement>()
const graphReviewQueue = ref<KnowledgeGraphEdge[]>([])
const reviewQueueLoading = ref(false)
const graphReviewLoadError = ref(false)
const canManagePublic = computed(() => userStore.permissions.includes('*:*:*')
  || userStore.permissions.includes('admin:ai:knowledge-manage'))
const lastSeq = ref(0)
let stopAiListener: (() => void) | null = null
let stopConnectionListener: (() => void) | null = null
let graphChart: echarts.ECharts | null = null
let graphResizeObserver: ResizeObserver | null = null
let exploreGraphChart: echarts.ECharts | null = null
let exploreGraphResizeObserver: ResizeObserver | null = null
let filePollTimer = 0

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
  void refreshModels()
  if (canManagePublic.value) void refreshGraphReviewQueue()
})

onBeforeUnmount(() => {
  window.clearTimeout(filePollTimer)
  stopAiListener?.()
  stopConnectionListener?.()
  graphResizeObserver?.disconnect()
  graphChart?.dispose()
  exploreGraphResizeObserver?.disconnect()
  exploreGraphChart?.dispose()
})

watch([graphNodes, graphEdges], () => { void renderGraph() }, { deep: true })
const { isAppliedDark: isDark } = useAiTheme()
watch(isDark, () => { void renderGraph(); void renderExploreGraph() })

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
    window.clearTimeout(filePollTimer)
    if (knowledgeFiles.value.some(file => file.indexStatus === 'PENDING' || file.indexStatus === 'RUNNING')) {
      filePollTimer = window.setTimeout(() => { void refreshFiles() }, 1500)
    }
  } catch { /* Permission errors do not block AI queries. */ }
  finally { filesLoading.value = false }
}

async function retryFileIndex(documentId: number) {
  await retryAiKnowledgeFile(documentId)
  await refreshFiles()
  ElMessage.success('文件索引重试任务已提交')
}

async function refreshModels() {
  modelLoading.value = true
  try {
    modelStatus.value = await getAiModels()
    if (!providerTouched.value) aiProvider.value = modelStatus.value.cloudConfigured ? 'CLOUD' : 'LOCAL'
  } catch {
    modelStatus.value = null
    if (!providerTouched.value) aiProvider.value = 'LOCAL'
  }
  finally { modelLoading.value = false }
}

async function testEmbedding() {
  embeddingTestLoading.value = true
  try {
    const dimensions = await testAiEmbedding()
    ElMessage.success(`本地 Embedding 正常，${dimensions} 维`)
  } finally { embeddingTestLoading.value = false }
}

async function testLlm() {
  llmTestLoading.value = true
  try {
    const result = await testAiLlm()
    ElMessage.success(result || 'LLM API 可用')
  } finally { llmTestLoading.value = false }
}

async function testLocalChat() {
  localChatTestLoading.value = true
  try { modelStatus.value = await testAiLocalChat(); ElMessage.success('本地聊天模型连通正常') }
  finally { localChatTestLoading.value = false }
}

async function runGraphDemo() {
  if (!canManagePublic.value || graphDemoRunning.value) return
  graphDemoRunning.value = true
  graphDemoResults.value = []
  try {
    graphDemoStage.value = '检查本地服务'
    modelStatus.value = await testAiLocalChat()
    if (!modelStatus.value.available || !modelStatus.value.pgvectorAvailable || !modelStatus.value.neo4jAvailable) {
      throw new Error('请先确认 Embedding、PGVector、Neo4j 和本地聊天模型均已就绪')
    }
    graphDemoStage.value = '上传工艺样例'
    const sample = new File(['工艺流程：车架焊接完成后必须进行焊缝外观检查。发现焊缝气孔时，工件进入返工工序；返工完成后必须再次进行焊缝外观检查，检查通过后方可进入总装。'], 'GraphRAG验收工艺样例.txt', { type: 'text/plain' })
    const file = await uploadAiKnowledgeFile(sample, 'PRIVATE')
    if (!file.taskId) throw new Error('文件已上传，但未返回索引任务编号')
    graphDemoStage.value = '等待向量与图谱索引'
    let task: AiKnowledgeTask | null = null
    for (let i = 0; i < 120; i += 1) {
      await new Promise(resolve => window.setTimeout(resolve, 1000))
      task = await getAiKnowledgeTask(file.taskId)
      await refreshFiles()
      if (task.status === 'INDEXED' || task.status === 'FAILED') break
    }
    if (!task || task.status !== 'INDEXED') throw new Error(task?.message || '文档索引超时或失败')
    graphDemoStage.value = '审核本次关系'
    await refreshGraphReviewQueue()
    const matching = graphReviewQueue.value.filter(edge => edge.documentSource === task?.source)
    for (const edge of matching) if (edge.relationId) await reviewAiGraphRelation(edge.relationId, 'APPROVED')
    await refreshGraphReviewQueue()
    graphDemoStage.value = '比较 RAG / GraphRAG / 融合'
    const prompt = '返工完成后为什么必须再次进行焊缝外观检查？'
    for (const [mode, label] of [['RAG', 'RAG'], ['GRAPHRAG', 'GraphRAG'], ['FUSED', '融合']] as const) {
      const started = performance.now()
      const result = await queryAi({ question: prompt, retrievalMode: mode, provider: 'LOCAL', days: 7 })
      graphDemoResults.value.push({ mode: label, model: result.model || modelStatus.value?.localChatModel || '本地规则摘要', sourceCount: result.sources?.length || 0, relationCount: result.graphEdges?.length || 0, durationMs: Math.round(performance.now() - started), answer: result.answer || result.message || '' })
    }
    graphDemoStage.value = '展示 GraphRAG 证据'
    question.value = prompt
    retrievalMode.value = 'GRAPHRAG'
    const result = await queryAi({ question: prompt, retrievalMode: 'GRAPHRAG', provider: 'LOCAL', days: 7 })
    answer.value = result.answer || result.message || ''
    sources.value = result.sources || []
    graphNodes.value = result.graphNodes || []
    graphEdges.value = result.graphEdges || []
    await refreshModels()
    ElMessage.success(`闭环演示完成，本次审核 ${matching.length} 条关系`)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : 'GraphRAG 演示失败')
  } finally { graphDemoRunning.value = false; graphDemoStage.value = '准备中'; await refreshFiles() }
}

async function searchGraph() {
  const q = graphQuery.value.trim()
  if (q.length < 2) return ElMessage.warning('请输入至少两个字符')
  graphSearching.value = true
  graphSearched.value = false
  graphSearchMessage.value = ''
  exploreGraphNodes.value = []
  exploreGraphEdges.value = []
  exploreGraphSources.value = []
  try {
    const result = await searchAiGraph(q)
    exploreGraphNodes.value = result.nodes || []
    exploreGraphEdges.value = result.edges || []
    exploreGraphSources.value = result.sources || []
    graphSearchStatus.value = result.status || 'EMPTY'
    graphSearchMessage.value = result.message || ''
    graphSearched.value = true
    await renderExploreGraph()
  } catch {
    exploreGraphNodes.value = []
    exploreGraphEdges.value = []
    exploreGraphSources.value = []
    graphSearchStatus.value = 'ERROR'
    graphSearchMessage.value = '图谱检索请求失败，未能确认是否存在匹配关系。'
    graphSearched.value = true
  } finally { graphSearching.value = false }
}

async function refreshGraphReviewQueue() {
  reviewQueueLoading.value = true
  graphReviewLoadError.value = false
  try { graphReviewQueue.value = await getAiGraphReviewQueue() }
  catch { graphReviewQueue.value = []; graphReviewLoadError.value = true }
  finally { reviewQueueLoading.value = false }
}

async function reviewGraph(row: KnowledgeGraphEdge, status: 'APPROVED' | 'REJECTED') {
  if (!row.relationId) return
  await reviewAiGraphRelation(row.relationId, status)
  await refreshGraphReviewQueue()
  ElMessage.success(status === 'APPROVED' ? '关系已审核并加入图谱' : '关系已驳回')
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

async function retryKnowledge(taskId: string) {
  indexingKnowledge.value = true
  try {
    knowledgeTask.value = await retryAiKnowledgeTask(taskId)
    ElMessage.success('已提交索引重试任务')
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
      retrievalMode: retrievalMode.value,
      provider: aiProvider.value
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
    retrievalMode: retrievalMode.value,
    provider: aiProvider.value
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
      sessionId,
      provider: aiProvider.value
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
    ...graphAppearance(),
    legend: [{ data: categories, bottom: 0, textStyle: { color: isDark.value ? '#c1c4b9' : '#333' } }],
    series: [{
      type: 'graph',
      label: { color: isDark.value ? '#e8e7e0' : '#333' },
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
        documentSource: edge.documentSource,
        evidence: edge.evidence
      })),
      force: { repulsion: 220, edgeLength: 110 },
      edgeSymbol: ['none', 'arrow'],
      edgeSymbolSize: 8,
      edgeLabel: { show: true, formatter: (params: any) => params.data.type || '' },
      lineStyle: { color: '#94a3b8', width: 1.5, curveness: 0.12 }
    }]
  })
}

async function renderExploreGraph() {
  await nextTick()
  const element = exploreGraphElement.value
  if (!element || exploreGraphNodes.value.length === 0) return
  if (!exploreGraphChart) {
    exploreGraphChart = echarts.init(element)
    exploreGraphResizeObserver = new ResizeObserver(() => exploreGraphChart?.resize())
    exploreGraphResizeObserver.observe(element)
  }
  const categories = [...new Set(exploreGraphNodes.value.map(node => node.type))]
  const colors = ['#138A72', '#3977B8', '#D27A36', '#B64B58', '#6E65A8']
  exploreGraphChart.setOption({
    animationDuration: 250,
    ...graphAppearance(),
    legend: [{ data: categories, bottom: 0, textStyle: { color: isDark.value ? '#c1c4b9' : '#333' } }],
    series: [{
      type: 'graph', layout: 'force', roam: true, draggable: true,
      label: { color: isDark.value ? '#e8e7e0' : '#333' },
      data: exploreGraphNodes.value.map(node => {
        const category = categories.indexOf(node.type)
        return {
          id: node.id, name: node.name, category, symbolSize: 38,
          itemStyle: { color: colors[category % colors.length] },
          label: { show: true, position: 'right' }, source: node.source
        }
      }),
      categories: categories.map(name => ({ name })),
      links: exploreGraphEdges.value.map(edge => ({
        source: edge.source, target: edge.target, name: edge.type, type: edge.type,
        documentSource: edge.documentSource, evidence: edge.evidence
      })),
      force: { repulsion: 220, edgeLength: 110 },
      edgeSymbol: ['none', 'arrow'], edgeSymbolSize: 8,
      edgeLabel: { show: true, formatter: (params: any) => params.data.type || '' },
      lineStyle: { color: '#94a3b8', width: 1.5, curveness: 0.12 }
    }]
  })
}
</script>

<style scoped>
.legacy-tools { container:ai-services / inline-size; display: flex; flex-direction: column; gap: 18px; }
.legacy-tools .file-manager { margin: 0; }
.mode-row > .muted { flex-shrink: 0; }
.mode-row .el-radio-group { flex-shrink: 0; }
.panel-heading { flex-wrap: wrap; }
.model-actions, .file-toolbar { flex-wrap: wrap; }
.readiness-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 10px; }
.readiness-grid > div { min-width: 0; display: grid; grid-template-columns: 1fr auto; align-items: center; gap: 6px 10px; padding: 12px; border: 1px solid var(--mes-border-color, var(--ai-line,#e5e7eb)); border-radius: 6px; }
.readiness-grid strong { font-size: 13px; }
.readiness-grid span, .readiness-grid small { grid-column: 1 / -1; color: var(--mes-text-secondary, var(--ai-muted,#6b7280)); font-size: 12px; overflow-wrap: anywhere; }
.readiness-grid .el-tag { grid-column: 2; grid-row: 1; }
.readiness-actions { display: flex; align-items: center; gap: 10px; margin-top: 12px; flex-wrap: wrap; }

.ai-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
}

.ai-panel {
  min-width: 0;
  padding: 20px;
  background: var(--mes-bg-card, var(--ai-surface,#fff));
  border: 1px solid var(--mes-border-color, var(--ai-line,#e5e7eb));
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
  color: var(--mes-text-secondary, var(--ai-muted,#6b7280));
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
  border-top: 1px solid var(--mes-border-color, var(--ai-line,#e5e7eb));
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
  color: var(--mes-text-secondary, var(--ai-muted,#6b7280));
  font-size: 12px;
  line-height: 1.5;
}

.mode-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
  margin-top: 12px;
}

.answer-box,
.plan-result {
  margin-top: 18px;
  padding: 16px;
  border-top: 1px solid var(--mes-border-color, var(--ai-line,#e5e7eb));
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
  color: var(--mes-text-secondary, var(--ai-muted,#6b7280));
  font-size: 12px;
}

.graph-result {
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--mes-border-color, var(--ai-line,#e5e7eb));
}

.graph-heading {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 8px;
}

.graph-heading span {
  color: var(--mes-text-secondary, var(--ai-muted,#6b7280));
  font-size: 12px;
}

.graph-canvas {
  width: 100%;
  height: 320px;
}

.graph-review {
  margin-top: 18px;
  padding-top: 14px;
  border-top: 1px solid var(--mes-border-color, var(--ai-line,#e5e7eb));
}

.model-selection,
.graph-search-row,
.model-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.graph-search-row :deep(.el-input) {
  max-width: 520px;
}

.file-manager {
  margin: 0 0 18px;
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
  color: var(--mes-text-secondary, var(--ai-muted,#6b7280));
  font-size: 13px;
}

@container ai-services (max-width: 899px) {
  .ai-grid {
    grid-template-columns: 1fr;
  }

  .panel-heading,
  .file-toolbar,
  .model-selection,
  .graph-search-row,
  .model-actions {
    align-items: flex-start;
    flex-wrap: wrap;
  }
}
.legacy-tools{gap:32px}.ai-panel{padding:0 0 28px;border:0;border-bottom:1px solid var(--ai-line,#e7e9e5);border-radius:0;background:var(--ai-surface,#fff);box-shadow:none}.panel-heading{gap:16px;margin-bottom:20px}.panel-heading h2{font-size:19px;font-weight:600;letter-spacing:0;color:var(--ai-ink,#262a28)}.panel-heading span,.muted{color:var(--ai-muted,#747c73);font-size:13px;line-height:1.85}.readiness-grid{grid-template-columns:repeat(2,minmax(0,1fr));gap:0 32px}.readiness-grid>div{padding:18px 0;border:0;border-top:1px solid var(--ai-line,#e7e9e5);border-radius:0}.readiness-grid strong{font-size:14px;font-weight:500}.readiness-grid span,.readiness-grid small{font-size:12px;color:var(--ai-muted,#747c73)}.model-selection{padding:14px 16px;background:var(--ai-soft,#f7f8f4);border-radius:5px}.model-actions{display:flex;align-items:center;flex-wrap:wrap;gap:8px}.model-actions>.el-button{margin:0}.ai-grid{gap:32px}.ai-panel :deep(.el-button){border-radius:5px;box-shadow:none}
@container ai-services (max-width:899px){.readiness-grid{grid-template-columns:minmax(0,1fr)}.ai-grid{grid-template-columns:minmax(0,1fr)}.panel-heading{align-items:flex-start}.panel-heading h2{font-size:18px}.ai-panel{padding-bottom:24px}.legacy-tools{gap:25px}.model-selection{overflow-wrap:anywhere}.model-actions{width:100%}}
.mode-row>.muted{flex-shrink:1;max-width:100%;white-space:normal;overflow-wrap:anywhere}.mode-row,.query-controls,.model-selection{min-width:0}.model-selection strong{overflow-wrap:anywhere}

.panel-heading { align-items: flex-start; }
.panel-heading h2 { font-family: var(--ai-heading-font); }
.model-selection>span:first-child { min-width: 116px; }
.model-selection .muted { flex-basis: 100%; }
.model-actions { gap: 8px; }
.ai-panel :deep(.el-form-item__label) { font-size: 14px; }
.ai-panel :deep(.el-input),.ai-panel :deep(.el-select) { max-width: 100%; }
@container ai-services (max-width: 600px) {
  .model-selection { padding: 12px; gap: 8px; }
  .model-actions { gap: 8px; }
  .model-actions>.el-button { margin: 0; }
}
</style>
