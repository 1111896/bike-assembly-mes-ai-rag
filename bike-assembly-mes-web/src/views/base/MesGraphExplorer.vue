<template>
  <section class="mes-graph" aria-labelledby="mes-graph-title">
    <header class="graph-heading">
      <div>
        <span class="graph-eyebrow">RELATIONSHIP EXPLORER</span>
        <h2 id="mes-graph-title">MES 业务关系</h2>
        <p>只读查看物料、工艺路线与生产工单之间的已同步关系。</p>
      </div>
      <span class="graph-signal" :class="`is-${result?.status || 'idle'}`">
        <i />{{ statusLabel }}
      </span>
    </header>

    <div class="graph-toolbar">
      <label class="graph-field">
        <span>关系类型</span>
        <el-select v-model="kind" aria-label="关系类型">
          <el-option v-for="option in availableKinds" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
      </label>
      <label class="graph-field graph-id-field">
        <span>{{ idLabel }}</span>
        <el-input-number v-model="recordId" :min="1" :precision="0" controls-position="right" aria-label="业务记录 ID" />
      </label>
      <el-button type="primary" :loading="loading" @click="loadGraph">
        <el-icon><Search /></el-icon>查询关系
      </el-button>
      <span class="graph-help">关系查询遵循当前账号的数据范围，不影响 MES 业务写入。</span>
    </div>

    <el-alert v-if="result && result.status !== 'READY'" :title="result.message" :type="result.status === 'EMPTY' ? 'info' : 'warning'" show-icon :closable="false" />
    <div v-if="result?.status === 'READY'" class="graph-summary" aria-live="polite">
      <span><b>{{ result.nodes.length }}</b> 个实体</span>
      <span><b>{{ result.edges.length }}</b> 条关系</span>
      <span>关系数据来自 MES 主数据投影</span>
    </div>
    <div v-if="result?.status === 'READY'" class="graph-legend" aria-label="实体类型">
      <span v-for="category in graphCategories" :key="category.type"><i :style="{ background: category.color }" />{{ category.label }}</span>
    </div>

    <div v-if="result?.status === 'READY'" class="graph-results">
      <div ref="chartElement" class="graph-canvas" role="img" aria-label="MES 业务关系图，可拖动实体并缩放查看" />
      <div class="graph-table-wrap">
        <div class="graph-table-heading"><strong>关系明细</strong><span>{{ result.edges.length }} 条</span></div>
        <el-table :data="result.edges" size="small" max-height="380">
          <el-table-column label="起点" min-width="135"><template #default="{ row }">{{ row.sourceName }}</template></el-table-column>
          <el-table-column label="关系" width="125"><template #default="{ row }"><span class="relation-type">{{ relationLabel(row.type) }}</span></template></el-table-column>
          <el-table-column label="终点" min-width="135"><template #default="{ row }">{{ row.targetName }}</template></el-table-column>
          <el-table-column prop="evidence" label="说明" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ row.evidence || row.documentSource || 'MES 主数据关系' }}</template>
          </el-table-column>
        </el-table>
      </div>
    </div>

    <div v-else-if="!result" class="graph-placeholder">
      <span class="graph-placeholder-icon"><el-icon><Share /></el-icon></span>
      <strong>选择业务记录，查看关联路径</strong>
      <span>支持 BOM 子件、工艺工序和工单路线关系</span>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Share } from '@element-plus/icons-vue'
import * as echarts from 'echarts'
import { getMesGraph, type MesGraphKind, type MesGraphQueryResult } from '@/api/mesGraph'
import { usePermissionStore } from '@/stores/permission'

const permissionStore = usePermissionStore()
const options: { value: MesGraphKind; label: string; idLabel: string; permission: string }[] = [
  { value: 'BOM', label: 'BOM 物料追溯', idLabel: '物料 ID', permission: 'admin:bom:view' },
  { value: 'ROUTE', label: '工艺路线', idLabel: '路线 ID', permission: 'admin:route:view' },
  { value: 'WORK_ORDER', label: '生产工单', idLabel: '工单 ID', permission: 'admin:work-order:view' }
]
const availableKinds = computed(() => options.filter(option => permissionStore.hasPermission(option.permission)))
const kind = ref<MesGraphKind>('BOM')
const recordId = ref(1)
const result = ref<MesGraphQueryResult | null>(null)
const loading = ref(false)
const chartElement = ref<HTMLElement>()
let chart: echarts.ECharts | null = null
let resizeObserver: ResizeObserver | null = null
const activeOption = computed(() => options.find(option => option.value === kind.value) || options[0])
const idLabel = computed(() => activeOption.value.idLabel)
const nodeTypeLabels: Record<string, string> = {
  ITEM: '产品物料', BOM: '物料清单', MATERIAL: '原材料', ROUTE: '工艺路线',
  PROCESS: '工序', WORK_ORDER: '生产工单', WORK_UNIT: '生产单元', EQUIPMENT: '设备', INSPECTION: '质检单'
}
const relationLabels: Record<string, string> = {
  HAS_BOM: '关联物料清单', USES: '使用物料', HAS_STEP: '包含工序',
  ROUTES_THROUGH: '经过工序', PRODUCES: '生产产品', ASSIGNED_TO: '分配至', RELATED_TO: '业务关联'
}
const graphPalette = ['#167d72', '#3877a8', '#c47a31', '#8a648c', '#607d8b']
const graphCategories = computed(() => [...new Set((result.value?.nodes || []).map(node => node.type))]
  .map((type, index) => ({ type, label: nodeTypeLabels[type] || type, color: graphPalette[index % graphPalette.length] })))
const statusLabel = computed(() => result.value?.status === 'READY' ? '图谱已连接'
  : result.value?.status === 'EMPTY' ? '暂无关系'
    : result.value?.status ? '服务暂不可用' : '等待查询')

watch(availableKinds, values => {
  if (!values.some(option => option.value === kind.value) && values[0]) kind.value = values[0].value
}, { immediate: true })
watch(result, () => { void renderGraph() }, { deep: true })
watch(kind, () => { result.value = null })
onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  chart?.dispose()
})

async function loadGraph() {
  if (!availableKinds.value.some(option => option.value === kind.value)) {
    ElMessage.warning('当前账号没有此类业务数据的查看权限')
    return
  }
  if (!Number.isSafeInteger(recordId.value) || recordId.value < 1) {
    ElMessage.warning('请输入有效的业务记录 ID')
    return
  }
  loading.value = true
  result.value = null
  try {
    result.value = await getMesGraph(kind.value, recordId.value)
  } catch {
    result.value = { status: 'UNAVAILABLE', message: '关系查询暂不可用，请稍后重试。', nodes: [], edges: [] }
  } finally {
    loading.value = false
  }
}

async function renderGraph() {
  await nextTick()
  const element = chartElement.value
  if (!element || result.value?.status !== 'READY') {
    chart?.clear()
    return
  }
  if (!chart) {
    chart = echarts.init(element)
    resizeObserver = new ResizeObserver(() => chart?.resize())
    resizeObserver.observe(element)
  }
  const compact = element.clientWidth < 520
  const categories = [...new Set(result.value.nodes.map(node => node.type))]
  const categoryLabels = categories.map(type => nodeTypeLabels[type] || type)
  const palette = graphPalette
  chart.setOption({
    animationDuration: 280,
    color: palette,
    tooltip: { trigger: 'item', formatter: (params: { dataType?: string; data?: { name?: string; type?: string; sourceName?: string; targetName?: string } }) => params.dataType === 'edge'
      ? `${params.data?.sourceName || ''} → ${params.data?.targetName || ''}<br/>${relationLabel(params.data?.type || '')}`
      : `${params.data?.name || ''}<br/>${nodeTypeLabels[params.data?.type || ''] || params.data?.type || ''}` },
    series: [{
      type: 'graph', layout: compact ? 'circular' : 'force', roam: true, draggable: true,
      force: compact ? undefined : { repulsion: 430, edgeLength: 150, gravity: 0.08 },
      circular: { rotateLabel: false },
      label: { show: true, position: compact ? 'bottom' : 'right', color: '#263a35', fontSize: compact ? 10 : 12,
        formatter: (params: { name?: string }) => {
          const name = params.name || ''
          return compact && name.length > 6 ? `${name.slice(0, 5)}…` : name
        } },
      edgeLabel: { show: false },
      lineStyle: { color: '#a7b7b1', width: 1.5, curveness: 0.12 },
      emphasis: { focus: 'adjacency', lineStyle: { width: 3 } },
      data: result.value.nodes.map(node => ({
        id: node.id, name: node.name, type: node.type, category: categories.indexOf(node.type),
        symbolSize: compact ? 36 : 44, itemStyle: { color: palette[categories.indexOf(node.type) % palette.length], borderColor: '#fff', borderWidth: 2 },
        label: { show: true, position: compact ? 'bottom' : 'right' }
      })),
      categories: categoryLabels.map(name => ({ name })),
      links: result.value.edges.map(edge => ({ source: edge.source, target: edge.target, type: edge.type, sourceName: edge.sourceName, targetName: edge.targetName }))
    }]
  })
}

function relationLabel(type: string) {
  return relationLabels[type] || type
}
</script>

<style scoped>
.mes-graph { --graph-ink: #20332e; --graph-muted: #687872; --graph-line: #dfe7e3; min-width: 0; color: var(--graph-ink); }
.graph-heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 18px; padding: 8px 2px 20px; }
.graph-eyebrow { color: #49847a; font-size: 10px; font-weight: 700; letter-spacing: 1px; }
.graph-heading h2 { margin: 4px 0 6px; font-size: 21px; font-weight: 650; line-height: 1.35; }
.graph-heading p { color: var(--graph-muted); font-size: 13px; line-height: 1.6; }
.graph-signal { display: inline-flex; align-items: center; gap: 8px; padding: 7px 10px; border: 1px solid var(--graph-line); border-radius: 6px; color: var(--graph-muted); font-size: 12px; white-space: nowrap; }
.graph-signal i { width: 7px; height: 7px; border-radius: 50%; background: #87958f; }
.graph-signal.is-READY i { background: #16866f; }
.graph-signal.is-UNAVAILABLE i, .graph-signal.is-ERROR i { background: #c4514c; }
.graph-toolbar { display: flex; align-items: flex-end; gap: 12px; padding: 14px; margin-bottom: 14px; border: 1px solid var(--graph-line); border-radius: 8px; background: #f5f8f6; flex-wrap: wrap; }
.graph-field { display: flex; flex-direction: column; gap: 5px; min-width: 170px; color: var(--graph-muted); font-size: 11px; }
.graph-field :deep(.el-select), .graph-id-field :deep(.el-input-number) { width: 100%; }
.graph-id-field { width: 140px; min-width: 120px; }
.graph-help { align-self: center; margin-left: auto; color: #75827d; font-size: 11px; }
.graph-summary { display: flex; gap: 20px; align-items: center; padding: 10px 2px; color: var(--graph-muted); font-size: 12px; }
.graph-summary b { color: #203b34; font-size: 15px; }
.graph-summary span:last-child { margin-left: auto; }
.graph-legend { display: flex; flex-wrap: wrap; gap: 8px 16px; padding: 0 2px 8px; color: var(--graph-muted); font-size: 11px; }
.graph-legend span { display: inline-flex; align-items: center; gap: 6px; }
.graph-legend i { width: 8px; height: 8px; flex: 0 0 8px; border-radius: 50%; }
.graph-results { display: grid; grid-template-columns: minmax(0, 1.2fr) minmax(340px, .8fr); gap: 16px; align-items: start; margin-top: 8px; }
.graph-canvas { width: 100%; height: 440px; min-width: 0; border: 1px solid var(--graph-line); border-radius: 8px; background: linear-gradient(180deg, #fbfdfc, #f6f9f7); }
.graph-table-wrap { min-width: 0; border: 1px solid var(--graph-line); border-radius: 8px; overflow: hidden; }
.graph-table-heading { display: flex; justify-content: space-between; align-items: center; padding: 13px 14px; border-bottom: 1px solid var(--graph-line); font-size: 13px; }
.graph-table-heading span { color: var(--graph-muted); font-size: 11px; }
.relation-type { color: #3f7168; font-size: 11px; font-weight: 600; }
.graph-placeholder { display: flex; align-items: center; flex-direction: column; gap: 7px; min-height: 270px; justify-content: center; color: var(--graph-muted); text-align: center; }
.graph-placeholder strong { color: var(--graph-ink); font-size: 14px; font-weight: 600; }
.graph-placeholder > span:last-child { font-size: 12px; }
.graph-placeholder-icon { display: grid; width: 42px; height: 42px; margin-bottom: 4px; place-items: center; border-radius: 10px; color: #287669; background: #e8f2ee; font-size: 19px; }
.graph-placeholder-icon :deep(svg) { width: 20px; height: 20px; }
@media (max-width: 900px) { .graph-results { grid-template-columns: 1fr; } .graph-canvas { height: 380px; } .graph-help { width: 100%; margin-left: 0; } }
@media (max-width: 560px) { .graph-heading { flex-direction: column; } .graph-toolbar { align-items: stretch; } .graph-field, .graph-id-field { width: 100%; } .graph-summary { flex-wrap: wrap; gap: 8px 16px; } .graph-summary span:last-child { width: 100%; margin-left: 0; } .graph-canvas { height: 320px; } }
</style>
