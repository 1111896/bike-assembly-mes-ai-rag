<template>
  <PageContainer :title="embedded ? undefined : 'GraphRAG 图谱'" :description="embedded ? undefined : '查看已审核的 MES 实体关系、来源证据和当前运行状态。'" :class="{ 'embedded-graph': embedded }">
    <section class="graph-shell">
      <header class="toolbar">
        <div>
          <h2>知识关系浏览</h2>
          <p>图谱检索只返回当前账号可见范围；私有资料不会发送到云端抽取。</p>
        </div>
        <div class="toolbar-actions">
          <el-tag :type="healthType">{{ healthLabel }}</el-tag>
          <el-button
            v-permission="'admin:ai:knowledge-manage'"
            size="small"
            :disabled="!health?.neo4jReachable"
            :loading="syncing"
            @click="syncMesGraph"
          >同步 MES 主数据</el-button>
          <el-button link title="刷新状态" aria-label="刷新状态" :loading="loading" @click="loadHealth">
            <el-icon><Refresh /></el-icon>
          </el-button>
        </div>
      </header>

      <el-alert
        v-if="health && (health.status !== 'READY' || !health.privateExtractionAvailable)"
        :title="health.message"
        :description="health.privateScopeMessage"
        :type="['UNAVAILABLE', 'DISABLED'].includes(health.status) ? 'error' : 'warning'"
        show-icon
        :closable="false"
      />

      <div class="health-grid" v-if="health">
        <div><span>Neo4j</span><strong>{{ health.neo4jReachable ? '已连接' : '不可用' }}</strong></div>
        <div><span>公共抽取</span><strong>{{ health.extractionAvailable ? '可用' : '不可用' }}</strong></div>
        <div><span>私有图谱抽取</span><strong>{{ health.privateExtractionAvailable ? '本地模型可用' : '未配置本地模型' }}</strong></div>
      </div>

      <div class="search-row">
        <el-input v-model="query" clearable maxlength="120" placeholder="搜索工序、物料、设备、缺陷或工单" @keyup.enter="search">
          <template #prefix><el-icon><Search /></el-icon></template>
        </el-input>
        <el-select v-model="scope" aria-label="图谱范围" style="width: 150px">
          <el-option label="全部可见范围" value="ALL" />
          <el-option label="仅公共关系" value="PUBLIC" />
          <el-option label="仅个人关系" value="PRIVATE" />
        </el-select>
        <el-button type="primary" :loading="searching" @click="search">
          <el-icon><Search /></el-icon>
          检索图谱
        </el-button>
      </div>

      <div class="search-row mes-query-row">
        <el-select v-model="mesKind" aria-label="MES关系类型" style="width: 150px">
          <el-option label="BOM追溯" value="BOM" />
          <el-option label="工艺路线" value="ROUTE" />
          <el-option label="工单路线" value="WORK_ORDER" />
        </el-select>
        <el-input-number v-model="mesId" :min="1" :precision="0" controls-position="right" aria-label="业务记录ID" />
        <el-button type="primary" plain :loading="mesSearching" @click="queryMesRelations">查询业务关系</el-button>
        <span class="query-hint">按业务记录 ID 查询已同步到 Neo4j 的关系</span>
      </div>

      <div v-if="searched" class="result-meta">
        <el-tag size="small">{{ nodes.length }} 个实体</el-tag>
        <el-tag size="small" type="success">{{ edges.length }} 条已审核关系</el-tag>
        <span v-if="sources.length">来源：{{ sources.join('、') }}</span>
      </div>
      <el-alert
        v-if="searched && ['DISABLED', 'UNAVAILABLE', 'ERROR'].includes(searchStatus)"
        :title="searchMessage"
        type="error"
        show-icon
        :closable="false"
      />

      <div ref="chartElement" class="graph-canvas" v-show="nodes.length" />
      <el-empty v-if="searched && !nodes.length" :description="searchMessage || '没有命中已审核关系'" :image-size="90" />

      <el-table v-if="edges.length" :data="edges" stripe class="edge-table">
        <el-table-column label="实体关系" min-width="280">
          <template #default="{ row }">{{ row.sourceName }} → {{ row.targetName }}</template>
        </el-table-column>
        <el-table-column prop="type" label="关系" width="150" />
        <el-table-column prop="scope" label="范围" width="100">
          <template #default="{ row }">
            <el-tag size="small" :type="row.scope === 'PUBLIC' ? 'success' : 'info'">{{ row.scope || '-' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="documentSource" label="来源" min-width="180" show-overflow-tooltip />
        <el-table-column prop="evidence" label="证据" min-width="260" show-overflow-tooltip />
      </el-table>
    </section>

    <section class="graph-shell review-shell">
      <header class="toolbar">
        <div>
          <h2>待审核关系</h2>
          <p>审核通过后才会进入问答检索结果。</p>
        </div>
        <el-button link :loading="reviewLoading" @click="loadReview">
          <el-icon><Refresh /></el-icon>
          刷新
        </el-button>
      </header>
      <el-table v-if="reviewQueue.length" :data="reviewQueue" stripe>
        <el-table-column label="关系" min-width="260">
          <template #default="{ row }">{{ row.sourceName }} → {{ row.targetName }}</template>
        </el-table-column>
        <el-table-column prop="type" label="类型" width="140" />
        <el-table-column prop="documentSource" label="来源" min-width="180" />
        <el-table-column prop="evidence" label="证据" min-width="260" show-overflow-tooltip />
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" @click="review(row, 'APPROVED')">通过</el-button>
            <el-button link type="danger" @click="review(row, 'REJECTED')">驳回</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty
        v-else
        :description="reviewLoadError ? '读取失败，当前不能确认待审核关系数量' : '暂无待审核关系'"
        :image-size="70"
      />
    </section>
  </PageContainer>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import PageContainer from '@/components/PageContainer.vue'
import { useAiTheme } from '@/composables/useAiTheme'
import { graphAppearance } from './graphTheme'
import {
  getAiGraphHealth,
  getAiGraphReviewQueue,
  queryMesGraph,
  reviewAiGraphRelation,
  searchAiGraph,
  syncAiMesGraph,
  type AiGraphHealth,
  type AiGraphSyncResult,
  type KnowledgeGraphEdge,
  type KnowledgeGraphNode,
  type MesGraphKind
} from '@/api/ai'

withDefaults(defineProps<{ embedded?: boolean }>(), { embedded: false })

const query = ref('')
const mesKind = ref<MesGraphKind>('BOM')
const mesId = ref(1)
const { isAppliedDark: isDark } = useAiTheme()
const scope = ref<'ALL' | 'PUBLIC' | 'PRIVATE'>('ALL')
const loading = ref(false)
const searching = ref(false)
const reviewLoading = ref(false)
const syncing = ref(false)
const mesSearching = ref(false)
const searched = ref(false)
const searchStatus = ref('EMPTY')
const searchMessage = ref('')
const health = ref<AiGraphHealth | null>(null)
const nodes = ref<KnowledgeGraphNode[]>([])
const edges = ref<KnowledgeGraphEdge[]>([])
const sources = ref<string[]>([])
const reviewQueue = ref<KnowledgeGraphEdge[]>([])
const reviewLoadError = ref(false)
const chartElement = ref<HTMLElement>()
let chart: echarts.ECharts | null = null
let observer: ResizeObserver | null = null

const healthLabel = computed(() => health.value?.status === 'READY' ? '运行正常'
  : health.value?.status === 'DEGRADED' ? '部分降级' : '不可用')
const healthType = computed(() => health.value?.status === 'READY' ? 'success'
  : health.value?.status === 'DEGRADED' ? 'warning' : 'danger')

onMounted(() => {
  void loadHealth()
  void loadReview()
})
onBeforeUnmount(() => {
  observer?.disconnect()
  chart?.dispose()
})
watch([nodes, edges], () => { void renderGraph() }, { deep: true })
watch(isDark, () => { void renderGraph() })

async function loadHealth() {
  loading.value = true
  try {
    health.value = await getAiGraphHealth()
  } catch {
    health.value = {
      enabled: false,
      neo4jReachable: false,
      extractionAvailable: false,
      privateExtractionAvailable: false,
      status: 'UNAVAILABLE',
      message: '无法读取 GraphRAG 运行状态，请检查服务连接和当前账号权限',
      privateScopeMessage: '状态未知时不会把空结果视为检索成功。'
    }
  } finally { loading.value = false }
}

async function search() {
  const value = query.value.trim()
  if (value.length < 2) return ElMessage.warning('请输入至少两个字符')
  searching.value = true
  searched.value = false
  searchMessage.value = ''
  nodes.value = []
  edges.value = []
  sources.value = []
  try {
    const result = await searchAiGraph(value, scope.value)
    nodes.value = result.nodes || []
    edges.value = result.edges || []
    sources.value = result.sources || []
    searchStatus.value = result.status || 'EMPTY'
    searchMessage.value = result.message || ''
    searched.value = true
  } catch {
    nodes.value = []
    edges.value = []
    sources.value = []
    searchStatus.value = 'ERROR'
    searchMessage.value = '图谱检索请求失败，未能确认是否存在匹配关系。'
    searched.value = true
  } finally { searching.value = false }
}

async function queryMesRelations() {
  if (!Number.isSafeInteger(mesId.value) || mesId.value < 1) {
    return ElMessage.warning('请输入有效的业务记录 ID')
  }
  mesSearching.value = true
  searched.value = false
  nodes.value = []
  edges.value = []
  sources.value = []
  try {
    const result = await queryMesGraph(mesKind.value, mesId.value)
    nodes.value = result.nodes || []
    edges.value = result.edges || []
    sources.value = [...new Set(edges.value.map(edge => edge.documentSource).filter(Boolean) as string[])]
    searchStatus.value = result.status || 'EMPTY'
    searchMessage.value = result.message || ''
    searched.value = true
  } catch {
    searchStatus.value = 'UNAVAILABLE'
    searchMessage.value = 'MES关系查询失败，请检查图谱服务和数据同步状态。'
    searched.value = true
  } finally { mesSearching.value = false }
}

async function loadReview() {
  reviewLoading.value = true
  reviewLoadError.value = false
  try { reviewQueue.value = await getAiGraphReviewQueue() }
  catch { reviewQueue.value = []; reviewLoadError.value = true }
  finally { reviewLoading.value = false }
}

async function syncMesGraph() {
  syncing.value = true
  try {
    const result: AiGraphSyncResult = await syncAiMesGraph()
    ElMessage.success(`同步完成：${result.graphNodes} 个实体，${result.graphRelations} 条关系`)
    if (query.value.trim()) await search()
  } finally { syncing.value = false }
}

async function review(row: KnowledgeGraphEdge, status: 'APPROVED' | 'REJECTED') {
  if (!row.relationId) return
  await reviewAiGraphRelation(row.relationId, status)
  ElMessage.success(status === 'APPROVED' ? '关系已通过' : '关系已驳回')
  await loadReview()
  if (query.value.trim()) await search()
}

async function renderGraph() {
  await nextTick()
  if (!chartElement.value || !nodes.value.length) {
    chart?.clear()
    return
  }
  if (!chart) {
    chart = echarts.init(chartElement.value)
    observer = new ResizeObserver(() => chart?.resize())
    observer.observe(chartElement.value)
  }
  const categories = [...new Set(nodes.value.map(node => node.type))]
  const colors = ['#138A72', '#3977B8', '#D27A36', '#B64B58', '#6E65A8']
  chart.setOption({
    animationDuration: 250,
    ...graphAppearance(),
    legend: [{ data: categories, bottom: 0, textStyle: { color: isDark.value ? '#c1c4b9' : '#333' } }],
    series: [{
      type: 'graph', layout: 'force', roam: true, draggable: true,
      force: { repulsion: 420, edgeLength: 150 },
      label: { color: isDark.value ? '#e8e7e0' : '#333' },
      data: nodes.value.map(node => ({
        id: node.id, name: node.name, category: categories.indexOf(node.type),
        symbolSize: 42, itemStyle: { color: colors[categories.indexOf(node.type) % colors.length] },
        label: { show: true, position: 'right' }
      })),
      categories: categories.map(name => ({ name })),
      links: edges.value.map(edge => ({ source: edge.source, target: edge.target, name: edge.type }))
    }]
  })
}
</script>

<style scoped>
.embedded-graph.page-container { container:ai-graph / inline-size; padding: 0; min-height: 0; border: 0; box-shadow: none; background: transparent; }
.embedded-graph .graph-shell { padding: 0; border: 0; }
.embedded-graph .review-shell { border-top: 1px solid var(--ai-line,#edf1e7); padding-top: 20px; margin-top: 24px; }
.embedded-graph .search-row { flex-wrap: wrap; }
.mes-query-row { margin-top: 10px; }
.query-hint { color: var(--el-text-color-secondary); font-size: 12px; }
.embedded-graph .search-row .el-input { flex: 1 1 320px; max-width: none; }
.embedded-graph .toolbar { flex-wrap: wrap; }


.graph-shell { padding: 22px; background: var(--mes-bg-card, var(--ai-surface,#fff)); border: 1px solid var(--mes-border-color, var(--ai-line,#e5e7eb)); border-radius: 8px; }
.review-shell { margin-top: 16px; }
.toolbar, .toolbar-actions, .search-row, .result-meta { display: flex; align-items: center; gap: 12px; }
.toolbar { justify-content: space-between; margin-bottom: 16px; }
.toolbar h2 { margin: 0; font-size: 18px; }
.toolbar p { margin: 6px 0 0; color: var(--mes-text-secondary, var(--ai-muted,#6b7280)); font-size: 13px; }
.search-row { margin-top: 18px; }
  .search-row .el-input { max-width: 620px; }
.health-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px; margin-top: 16px; }
.health-grid div { padding: 12px 14px; background: var(--mes-bg-subtle, var(--ai-soft,#f7f8fa)); border-radius: 6px; }
.health-grid span, .health-grid strong { display: block; }
.health-grid span { color: var(--mes-text-secondary, var(--ai-muted,#6b7280)); font-size: 12px; }
.health-grid strong { margin-top: 5px; font-size: 14px; }
.result-meta { margin: 16px 0 8px; color: var(--mes-text-secondary, var(--ai-muted,#6b7280)); font-size: 12px; }
.graph-canvas { width: 100%; height: 430px; margin: 10px 0 16px; }
.edge-table { margin-top: 12px; }
@media (max-width: 700px) {
  .health-grid { grid-template-columns: 1fr; }
  .search-row { align-items: stretch; flex-direction: column; }
  .search-row .el-input { max-width: none; }
  .toolbar { align-items: flex-start; }
}
.graph-shell{border:0;border-radius:0;padding:0;background:var(--ai-surface,#fff)}.page-heading h2,.panel-heading h2{color:var(--ai-ink,#262a28);font-weight:600}.graph-canvas{border:1px solid var(--ai-line,#e7e9e5);border-radius:5px;background:var(--ai-soft,#fcfdfa)}.embedded-graph .graph-canvas{height:clamp(360px,calc(100dvh - 430px),720px)}

.embedded-graph .toolbar { align-items: flex-start; gap: 16px; margin-bottom: 24px; }
.embedded-graph .toolbar>div:first-child { min-width: 0; }
.embedded-graph .graph-shell>.toolbar h2 { font-family: var(--ai-heading-font); font-size: var(--ai-page-title); line-height: 1.3; }
.embedded-graph .toolbar p { font-size: 14px; line-height: 1.8; margin-top: 8px; }
.embedded-graph .toolbar-actions { flex-wrap: wrap; gap: 8px; }
.embedded-graph .health-grid { gap: 16px; }
.embedded-graph .search-row { gap: 12px; margin-top: 24px; }
@container ai-graph (max-width: 700px) {
  .health-grid { grid-template-columns: 1fr; }
  .search-row { align-items: stretch; flex-direction: column; }
  .embedded-graph .search-row .el-input { flex: none; width: 100%; max-width: none; }
  .embedded-graph .search-row .el-select { width: 100% !important; }
  .embedded-graph .graph-canvas { height: clamp(320px,calc(100dvh - 400px),480px); }
  .toolbar { flex-wrap: wrap; }
}

</style>
