<template>
  <div ref="workspaceSurface" class="workspace-surface" :class="{ 'has-selection': selected }">
    <section v-show="!selected && !detailLoading" class="workspace-content" :class="{ 'is-workspace-home': view === 'workspace', 'is-task-list': view === 'tasks' }">
      <header class="workspace-heading"><div><h2>{{ view === 'workspace' ? '工作区' : '任务' }}</h2><p>{{ view === 'workspace' ? '接着上一次的工作。' : '每项任务的进度、结果与依据。' }}</p></div><div class="workspace-heading-actions"><el-button text :loading="loading" aria-label="刷新任务和背景" @click="reload"><el-icon><Refresh /></el-icon></el-button><el-button type="primary" class="create-task-button" @click="composerOpen = true"><el-icon><Plus /></el-icon>新建任务</el-button></div></header>
      <div v-if="error" class="workspace-error" role="alert"><span>{{ error }}</span><el-button text @click="reload">重试</el-button></div>
      <div class="workspace-overview-grid">
        <main class="workspace-main-column">
      <div class="task-filter-bar"><div class="task-filters" role="group" aria-label="筛选任务状态"><button v-for="item in filters" :key="item.value" type="button" :class="{ active: filter === item.value }" :aria-pressed="filter === item.value" @click="filter = item.value">{{ item.label }}<span v-if="item.value === 'ACTIVE' && activeCount">{{ activeCount }}</span></button></div><label class="task-search"><el-icon><Search /></el-icon><input v-model="search" type="search" placeholder="搜索任务" aria-label="搜索任务" /></label></div>
      <section v-if="view === 'workspace' && filter === 'ALL' && !search && attentionTasks.length" class="attention-section" aria-label="需要处理的任务"><h3>需要处理</h3><button v-for="task in attentionTasks" :key="task.taskId" type="button" class="attention-row" @click="selectTask(task.taskId)"><span class="attention-mark" :class="{ running: taskActive(task.status) }">{{ taskActive(task.status) ? '·' : '!' }}</span><span class="attention-copy"><strong>{{ task.title }}</strong><small>{{ taskActive(task.status) ? '任务在后台执行，查看当前进展与依据。' : '结果已准备完成，请核对目标与业务依据。' }}</small></span><span class="attention-status">{{ taskLabels[task.status] || task.status }}<el-icon><ArrowRight /></el-icon></span></button></section>
      <div class="task-section-heading"><h3>{{ view === 'workspace' ? '最近工作' : '全部任务' }}<span>{{ filtered.length }}</span></h3><span v-if="view === 'workspace'">{{ activeWorkspace?.name || '通用背景' }} · 最近 200 项</span><span v-else>最近 200 项</span><el-select v-if="view === 'tasks'" v-model="workspaceId" clearable placeholder="所有工作区" aria-label="按工作区筛选"><el-option v-for="space in workspaces" :key="space.workspaceId" :label="space.name" :value="space.workspaceId" /></el-select></div>
      <p v-if="detailError && !selected" class="detail-error" role="alert">{{ detailError }}</p>
      <div v-if="loading && !tasks.length" class="task-skeleton" aria-label="正在加载任务"><i v-for="n in 3" :key="n" /></div>
      <div v-else-if="error && !tasks.length" class="task-empty"><h3>任务暂时未能加载</h3><p>可以重试，或从导航继续使用其他功能。</p><el-button @click="reload">重新加载</el-button></div>
      <div v-else-if="!filtered.length" class="task-empty"><el-icon><DocumentChecked /></el-icon><h3>{{ tasks.length ? '没有匹配的任务' : '还没有任务' }}</h3><p>{{ tasks.length ? '试试其他关键词或筛选条件。' : '创建一项分析或排产建议，过程和结果会保存在这里。' }}</p><el-button v-if="!tasks.length" @click="composerOpen = true">创建第一项任务<el-icon><ArrowRight /></el-icon></el-button></div>
      <AiTaskList v-else :tasks="filtered" @select="selectTask" @action="handleTaskAction" />
        </main>
        <aside v-if="view === 'workspace'" class="workspace-side-column" aria-label="工作区背景与快捷入口">
      <section class="context-card" @contextmenu.prevent="openWorkspaceMenu($event)"><div class="context-copy"><span class="editorial-index">01 / CONTEXT</span><h3>业务背景</h3><strong>{{ activeWorkspace?.name || '通用工作区' }}</strong><p>{{ activeWorkspace?.context || '添加产线、产品与关注目标，让任务沿用一致的背景。' }}</p><span class="privacy-caption"><el-icon><Lock /></el-icon>{{ activeWorkspace?.context ? '个人上下文 · 本地模型处理' : '按账号权限检索' }}</span></div><div class="context-controls"><el-select v-model="workspaceId" clearable placeholder="通用工作区" aria-label="切换工作区"><el-option v-for="space in workspaces" :key="space.workspaceId" :label="space.name" :value="space.workspaceId" /></el-select><div><el-button text @click="editWorkspace()">新建背景</el-button><el-button v-if="activeWorkspace" text @click="editWorkspace(activeWorkspace)">编辑</el-button><el-button text aria-label="工作区操作" aria-haspopup="menu" @click="openWorkspaceMenu($event)"><el-icon><MoreFilled /></el-icon></el-button></div></div></section>
      <p v-if="contextError" class="context-error" role="alert">{{ contextError }}<button type="button" @click="reload">重新加载背景</button></p>
        </aside>
      </div>
      <details v-if="view === 'workspace'" class="task-starters" open><summary><span class="editorial-index">02 / SCENARIOS</span><strong>常用场景</strong><el-icon><ArrowRight /></el-icon></summary><div class="starter-grid"><button v-for="(starter, index) in starters" :key="starter.title" type="button" @click="startFrom(starter.question)"><span class="starter-index">{{ String(index + 1).padStart(2, '0') }}</span><span><strong>{{ starter.title }}</strong><small>{{ starter.description }}</small></span><el-icon><TopRight /></el-icon></button></div></details>
      <p v-if="view === 'workspace'" class="workspace-footer"><el-icon><CircleCheck /></el-icon>任务与依据持续保存 · 业务操作逐项确认</p>
    </section>

    <Teleport to="body">
      <div v-if="workspaceMenu" class="workspace-menu-layer" @pointerdown.self="closeWorkspaceMenu">
        <div class="workspace-context-menu" role="menu" aria-label="工作区操作" :style="{ left: workspaceMenu.x + 'px', top: workspaceMenu.y + 'px' }">
          <div ref="workspaceMenuElement" class="workspace-context-menu-items" @keydown="onWorkspaceMenuKeydown">
            <button v-if="workspaceMenu.workspace" type="button" role="menuitem" @click="editWorkspace(workspaceMenu.workspace); workspaceMenu = null">编辑业务背景</button>
            <button type="button" role="menuitem" @click="startTaskInWorkspace(workspaceMenu.workspace); workspaceMenu = null">使用此背景新建任务</button>
          </div>
        </div>
      </div>
    </Teleport>

    <section v-if="selected || detailLoading" class="task-inspector" aria-label="任务详情" v-loading="detailLoading"><template v-if="selected">
      <header class="inspector-top"><button type="button" class="back-to-tasks" @click="closeDetail"><el-icon><ArrowLeft /></el-icon>返回任务列表</button><span><span class="connection-state" :class="connection">{{ taskActive(selected.status) ? ({ live: '实时更新', reconnecting: '正在重连', offline: '连接中断' }[connection]) : '已保存' }}</span></span><button type="button" aria-label="关闭任务详情" @click="closeDetail"><el-icon><Close /></el-icon></button></header>
      <div class="inspector-heading"><div class="inspector-title"><span class="task-status" :class="'status-' + selected.status.toLowerCase()"><i />{{ taskLabels[selected.status] || selected.status }}</span><h2>{{ selected.title }}</h2><p>{{ modeLabel(selected.retrievalMode) }} · {{ selected.provider === 'LOCAL' ? '本地模型' : '云端模型' }} · {{ formatTime(selected.createdAt) }}</p></div>
      <div class="inspector-actions"><el-button v-if="taskActive(selected.status)" size="small" :loading="busy" @click="stopTask">取消任务</el-button><el-button v-if="['FAILED', 'CANCELLED', 'DEGRADED', 'NO_EVIDENCE', 'FALLBACK'].includes(selected.status)" size="small" :loading="busy" @click="retrySelected"><el-icon><Refresh /></el-icon>重试</el-button><el-button v-if="selected.taskType === 'ANALYSIS' && selected.result && !taskActive(selected.status)" size="small" @click="$emit('continue', selected.conversationId)">继续对话<el-icon><ArrowRight /></el-icon></el-button><el-button v-if="connection === 'offline'" size="small" @click="selectTask(selected.taskId)">恢复连接</el-button></div>
      </div><div v-if="detailError" class="detail-error" role="alert">{{ detailError }}</div>
      <div class="inspector-tabs" role="tablist"><button v-for="tab in inspectorTabs" :key="tab.key" type="button" role="tab" :aria-selected="inspectTab === tab.key" :class="{ active: inspectTab === tab.key }" @click="inspectTab = tab.key">{{ tab.label }}<span v-if="tab.key === 'artifacts'">{{ selected.artifacts?.length || 0 }}</span></button></div>
      <div class="inspector-scroll">
        <template v-if="inspectTab === 'result'">
          <div class="task-result-layout"><div class="report-main">
          <div v-if="selected.errorMessage" class="result-notice error">{{ selected.errorMessage }}</div><div v-else-if="selected.status === 'CANCELLED'" class="result-notice">任务已取消，结果不会进入交付物。上游模型可能仍需时间停止计算。</div>
          <div v-else-if="selected.status === 'QUEUED'" class="pending-result"><el-icon><Clock /></el-icon><h3>任务已进入队列</h3><p>可以继续创建其他任务，或稍后回来查看。</p></div><div v-else-if="selected.status === 'RUNNING' && !selected.content" class="pending-result"><span class="running-orbit" /><h3>正在检索与分析</h3><p>执行过程会自动保存，关闭页面后任务仍会继续。</p></div>
          <div v-if="['DEGRADED', 'FALLBACK', 'NO_EVIDENCE'].includes(selected.status)" class="result-notice">{{ selected.status === 'NO_EVIDENCE' ? '当前范围内没有足够依据，请补充资料后重试。' : '部分来源或模型不可用，请结合下方依据核实结果。' }}</div>
          <TaskReport v-if="selected.content" :content="selected.content" />

          <section v-if="selected.plan" class="plan-constraints"><h3>排产审查</h3><p>风险级别：{{ selected.plan.riskLevel }} · {{ selected.plan.riskBasis }}</p><h4>资源与物料约束</h4><ul><li v-for="constraint in [...(selected.plan.resourceConstraints || []), ...(selected.plan.materialConstraints || [])]" :key="constraint">{{ constraint }}</li></ul><p>采纳状态：{{ selected.plan.status === 'PENDING_CONFIRMATION' ? '待确认' : '已采纳 · 不自动排产' }}</p><el-button v-if="can('admin:ai:plan-confirm') && selected.plan.status === 'PENDING_CONFIRMATION'" type="primary" @click="actionForm.operation = 'PLAN_CONFIRM'; inspectTab = 'approval'">审查并采纳建议</el-button></section>
          <details class="task-context-detail"><summary>原始问题与背景快照</summary><p>{{ selected.question }}</p><p v-if="selected.contextSnapshot">{{ selected.contextSnapshot }}</p><small>任务 {{ selected.taskId }}</small></details>
          </div><aside class="report-aside" aria-label="报告依据与执行概要"><details :open="evidenceExpanded" @toggle="evidenceExpanded = ($event.target as HTMLDetailsElement).open"><summary>引用与执行过程<el-icon><ArrowRight /></el-icon></summary><div class="report-aside-body"><section class="report-properties"><h3>任务信息</h3><dl><dt>任务类型</dt><dd>{{ selected.taskType === 'PLAN' ? '排产建议' : '业务分析' }}</dd><dt>检索方式</dt><dd>{{ modeLabel(selected.retrievalMode) }}</dd><dt>处理模型</dt><dd>{{ selected.provider === 'LOCAL' ? '本地模型' : '云端模型' }}</dd></dl></section>
          <section v-if="sources.length" class="result-sources"><h3>引用依据 <span>{{ sources.length }}</span></h3><div v-for="(source, i) in sources" :key="source"><span>{{ String(i + 1).padStart(2, '0') }}</span><p>{{ source }}</p></div></section>
          <section class="report-step-summary"><h3>执行过程 <span>{{ selected.steps?.length || 0 }} 步</span></h3><ol><li v-for="step in (selected.steps || []).slice(-4)" :key="step.nodeId + step.stepCode"><span>{{ step.status === 'COMPLETED' ? '✓' : '·' }}</span><div><strong>{{ step.stepName }}</strong><small>{{ step.detail || step.status }}</small></div></li></ol><button type="button" @click="inspectTab = 'steps'">查看完整执行记录<el-icon><ArrowRight /></el-icon></button></section></div></details></aside></div>
        </template>
        <template v-else-if="inspectTab === 'steps'"><h3 class="panel-heading">执行记录</h3><p class="panel-caption">工作流版本已绑定至任务对话，步骤由服务端记录。</p><ol class="task-timeline"><li v-for="(step, i) in selected.steps" :key="step.nodeId + step.stepCode" :class="{ running: step.status === 'RUNNING' }"><span>{{ step.status === 'COMPLETED' ? '✓' : i + 1 }}</span><div><strong>{{ step.stepName }}</strong><small>{{ step.detail || step.status }}</small><p v-if="step.sourceRefs?.length">{{ step.sourceRefs.join('、') }}</p><small>{{ step.durationMs != null ? step.durationMs + ' ms · ' : '' }}{{ step.status }}</small></div></li></ol><p v-if="!selected.steps?.length" class="panel-caption">{{ taskActive(selected.status) ? '等待第一个执行步骤…' : '本次执行没有记录步骤。' }}</p></template>
        <template v-else-if="inspectTab === 'artifacts'"><h3 class="panel-heading">可带走的工作成果</h3><p class="panel-caption">来源与结果一并保留，便于后续核验。</p><div v-if="!selected.artifacts?.length" class="result-notice">任务结束并产生结果后，交付物会显示在这里。</div><article v-for="artifact in selected.artifacts" :key="artifact.artifactId" class="artifact-card"><div><el-icon><Document /></el-icon><strong>{{ artifact.title }}</strong><span>{{ artifact.kind }}</span></div><div class="artifact-buttons"><el-button text size="small" @click="preview = artifact">预览</el-button><el-button text size="small" @click="copy(artifact.content)">复制</el-button><el-button text size="small" @click="exportArtifact(artifact)">导出<el-icon><Download /></el-icon></el-button></div></article></template>
        <template v-else>
          <h3 class="panel-heading">业务操作审查</h3><p class="panel-caption">核对目标、影响和依据后逐项确认。执行时会重新检查权限、数据范围与工单版本。</p>
          <el-form v-if="actionOptions.length && !taskActive(selected.status) && !['FAILED', 'CANCELLED', 'NO_EVIDENCE'].includes(selected.status)" label-position="top" class="approval-form"><el-form-item label="准备操作"><el-select v-model="actionForm.operation" aria-label="业务操作"><el-option v-for="option in actionOptions" :key="option.value" :label="option.label" :value="option.value" /></el-select></el-form-item><el-form-item v-if="actionForm.operation !== 'PLAN_CONFIRM'" label="工单 ID"><el-input-number v-model="actionForm.workOrderId" :min="1" :precision="0" controls-position="right" /></el-form-item><el-form-item label="操作依据"><el-input v-model="actionForm.reason" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="说明业务原因，并引用任务结果或来源" /></el-form-item><el-button :loading="busy" :disabled="!actionForm.operation || !actionForm.reason.trim()" @click="prepareAction">生成操作预览</el-button></el-form>
          <p v-if="!actionOptions.length" class="result-notice">当前账号没有业务操作确认权限。</p>
          <article v-for="action in actions" :key="action.actionId" class="approval-card"><div class="approval-heading"><strong>{{ action.target }}</strong><span :class="{ confirmed: action.status === 'CONFIRMED' }">{{ action.status === 'CONFIRMED' ? '已确认执行' : '待你确认' }}</span></div><dl><dt>操作</dt><dd>{{ operationLabel(action.operation) }}</dd><dt>影响</dt><dd>{{ action.impact }}</dd><dt>依据</dt><dd>{{ action.reason }}</dd><template v-if="action.expectedVersion != null"><dt>工单版本</dt><dd>v{{ action.expectedVersion }} · 状态 {{ action.expectedStatus }}</dd></template></dl><el-checkbox v-if="action.status !== 'CONFIRMED'" v-model="acknowledged[action.actionId]">我已核对该项操作的目标与影响</el-checkbox><el-button v-if="action.status !== 'CONFIRMED'" type="primary" :disabled="!acknowledged[action.actionId]" :loading="busy" @click="approve(action)">确认{{ operationLabel(action.operation) }}</el-button><small v-else>{{ formatTime(action.confirmedAt) }} · 确认记录已保存</small></article>
        </template>
      </div><footer v-if="selected.content && !taskActive(selected.status)" class="inspector-footer"><el-button text @click="copy(selected.content || '')"><el-icon><CopyDocument /></el-icon>复制结果</el-button><el-button text @click="exportReport"><el-icon><Download /></el-icon>导出报告</el-button></footer>
    </template></section>

    <el-dialog v-model="composerOpen" title="新建业务任务" width="min(640px, 94vw)" class="task-composer-dialog" :close-on-click-modal="!submitting">
      <p class="dialog-caption">后台执行，过程可见。AI 先分析，业务操作由你决定。</p>
      <el-form label-position="top" @submit.prevent="submitTask"><el-form-item label="任务目标"><el-input v-model="form.question" type="textarea" :rows="4" maxlength="1200" show-word-limit placeholder="例如：分析近 7 天质量异常，列出高频工序、相关工单和改进建议，并给出依据。" /></el-form-item><el-form-item label="任务名称（选填）"><el-input v-model="form.title" maxlength="120" placeholder="留空时使用任务目标前 40 字" /></el-form-item><div class="task-form-row"><el-form-item label="工作区"><el-select v-model="form.workspaceId" clearable placeholder="通用工作区"><el-option v-for="space in workspaces" :key="space.workspaceId" :label="space.name" :value="space.workspaceId" /></el-select></el-form-item><el-form-item label="任务类型"><el-select v-model="form.taskType"><el-option label="业务分析" value="ANALYSIS" /><el-option label="排产建议 · 待确认" value="PLAN" :disabled="!!formWorkspace?.context" /></el-select></el-form-item></div><div class="task-form-row"><el-form-item label="检索方式"><el-select v-model="form.retrievalMode"><el-option label="融合检索" value="FUSED" /><el-option label="文档 RAG" value="RAG" /><el-option label="图谱 GraphRAG" value="GRAPHRAG" /></el-select></el-form-item><el-form-item label="处理模型"><el-select v-model="form.provider" :disabled="!!formWorkspace?.context || form.taskType === 'PLAN'"><el-option label="本地模型" value="LOCAL" /><el-option label="云端模型 · 公开依据" value="CLOUD" /></el-select></el-form-item></div><div v-if="formWorkspace?.context" class="result-notice">该任务将保存背景快照，并使用本地模型处理私有上下文。</div><div v-if="form.taskType === 'PLAN'" class="result-notice">排产建议使用云端模型和公开依据。确认仅保存采纳记录，工单调整需另行逐项审批。</div><p v-if="submitError" class="detail-error" role="alert">{{ submitError }}</p></el-form>
      <template #footer><el-button :disabled="submitting" @click="composerOpen = false">取消</el-button><el-button type="primary" :loading="submitting" :disabled="!form.question.trim()" @click="submitTask">提交任务<el-icon><ArrowRight /></el-icon></el-button></template>
    </el-dialog>
    <el-dialog v-model="workspaceEditor" :title="editingWorkspaceId ? '编辑业务背景' : '新建工作区'" width="min(560px, 94vw)"><el-form label-position="top"><el-form-item label="名称"><el-input v-model="workspaceForm.name" maxlength="80" placeholder="例如：一号产线 · 质量改善" /></el-form-item><el-form-item label="业务上下文"><el-input v-model="workspaceForm.context" type="textarea" :rows="6" maxlength="600" show-word-limit placeholder="记录产品、产线、业务目标和约束。上下文会随任务保存快照。" /></el-form-item></el-form><p v-if="workspaceError" class="detail-error" role="alert">{{ workspaceError }}</p><template #footer><el-button @click="workspaceEditor = false">取消</el-button><el-button type="primary" :disabled="!workspaceForm.name.trim()" :loading="savingWorkspace" @click="persistWorkspace">保存背景</el-button></template></el-dialog>
    <el-dialog :model-value="!!preview" :title="preview?.title" width="min(860px, 94vw)" @close="preview = null"><TaskReport v-if="preview" :content="preview.content" /><template #footer><el-button v-if="preview" @click="exportArtifact(preview)">导出文件</el-button></template></el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowLeft, ArrowRight, Calendar, CircleCheck, Clock, Close, CopyDocument, DataAnalysis, Document, DocumentChecked, Download, FolderOpened, Lock, MoreFilled, Plus, Refresh, Search, Share, TopRight, Warning } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { cancelTask, confirmAction, createTask, getTask, listActions, listTasks, listWorkspaces, previewAction, retryTask, saveWorkspace, taskActive, taskLabels, watchTask, type AiTask, type AiWorkspace, type CreateTask, type TaskAction, type TaskArtifact } from '@/api/aiTasks'
import TaskReport from './TaskReport.vue'
import AiTaskList from './AiTaskList.vue'

const props = defineProps<{ view: 'workspace' | 'tasks'; active: boolean }>()
const emit = defineEmits<{ continue: [conversationId: number] }>()
const user = useUserStore()
const can = (permission: string) => user.permissions.includes('*:*:*') || user.permissions.includes(permission)
const tasks = ref<AiTask[]>([]), workspaces = ref<AiWorkspace[]>([])
const contextError = ref('')
const workspaceSurface = ref<HTMLElement>()
const evidenceExpanded = ref(true)
let layoutObserver: ResizeObserver | undefined
let evidenceIsWide: boolean | undefined
function updateEvidenceLayout(width: number) {
  if (width <= 0) return // v-show hides inactive pages; keep the last visible layout.
  const wide = width >= 1100
  if (wide !== evidenceIsWide) { evidenceExpanded.value = wide; evidenceIsWide = wide }
}
const workspaceId = ref<number>(), search = ref(''), filter = ref('ALL'), loading = ref(false), error = ref('')
const activeWorkspace = computed(() => workspaces.value.find(w => w.workspaceId === workspaceId.value))
const filters = [{ label: '全部', value: 'ALL' }, { label: '进行中', value: 'ACTIVE' }, { label: '待审查', value: 'NEEDS_REVIEW' }, { label: '已完成', value: 'DONE' }, { label: '异常 / 取消', value: 'ISSUES' }]
const isIssue = (status: string) => ['FAILED', 'CANCELLED', 'DEGRADED', 'NO_EVIDENCE', 'FALLBACK'].includes(status)
const scoped = computed(() => tasks.value.filter(t => !workspaceId.value || t.workspaceId === workspaceId.value))
const filtered = computed(() => scoped.value.filter(t => t.title.toLocaleLowerCase().includes(search.value.trim().toLocaleLowerCase()) && (filter.value === 'ALL' || filter.value === 'ACTIVE' && taskActive(t.status) || filter.value === 'DONE' && t.status === 'COMPLETED' || filter.value === 'ISSUES' && isIssue(t.status) || filter.value === t.status)))
const activeCount = computed(() => scoped.value.filter(t => taskActive(t.status)).length)
const attentionTasks = computed(() => scoped.value.filter(t => t.status === 'NEEDS_REVIEW' || taskActive(t.status)).slice(0, 3))
const starters = [
  { title: '质量异常分析', description: '找到高频问题与相关工序', question: '分析近 7 天的质量异常，列出高频工序、关联工单及改进建议，并给出来源。', icon: DataAnalysis },
  { title: '工单关系追溯', description: '串联生产、物料与质检依据', question: '梳理近期异常工单关联的工序、物料和质检记录，给出可核验的关系与来源。', icon: Share },
  { title: '库存与产能研判', description: '识别物料缺口与资源约束', question: '结合近期订单与库存分析物料缺口和产能风险，列出需要人工核查的事项与依据。', icon: Calendar }
]
let disposed = false, listTimer: ReturnType<typeof setInterval> | undefined
async function reload() {
  if (loading.value) return
  loading.value = true; error.value = ''
  const results = await Promise.allSettled([listTasks(), listWorkspaces()])
  if (disposed) return
  if (results[0].status === 'fulfilled') tasks.value = results[0].value
  else error.value = '任务列表暂时无法加载，已显示的内容会保留。'
  if (results[1].status === 'fulfilled') { workspaces.value = results[1].value; contextError.value = '' }
  else contextError.value = '业务背景暂时无法加载，任务列表仍可使用。'
  loading.value = false
}
const selected = ref<AiTask | null>(null), detailLoading = ref(false), detailError = ref(''), busy = ref(false)
const connection = ref<'live' | 'reconnecting' | 'offline'>('reconnecting')
const inspectTab = ref('result'), inspectorTabs = [{ key: 'result', label: '结果与依据' }, { key: 'steps', label: '过程' }, { key: 'artifacts', label: '交付物' }, { key: 'approval', label: '审批' }]
const sources = computed(() => selected.value?.result?.sources || selected.value?.plan?.sources || [])
let selection = 0, stream: AbortController | undefined, reconnectTimer: ReturnType<typeof setTimeout> | undefined
function disconnect() { stream?.abort(); stream = undefined; if (reconnectTimer) clearTimeout(reconnectTimer) }
function updateTask(task: AiTask) {
  selected.value = task
  const index = tasks.value.findIndex(t => t.taskId === task.taskId)
  if (index >= 0) tasks.value[index] = task
  else tasks.value.unshift(task)
}
async function selectTask(id: string) {
  const version = ++selection; disconnect(); detailLoading.value = true; detailError.value = ''; inspectTab.value = 'result'; actions.value = []; selected.value = null
  try {
    const task = await getTask(id)
    if (version !== selection || disposed) return
    updateTask(task); connection.value = 'reconnecting'; connect(id, version); loadActions(id, version)
  } catch { if (version === selection) detailError.value = '任务详情加载失败，请重新打开任务。' }
  finally { if (version === selection) detailLoading.value = false }
}
function connect(id: string, version: number) {
  if (version !== selection || disposed || !props.active || !selected.value || !taskActive(selected.value.status)) return
  stream = new AbortController(); const controller = stream
  watchTask(id, controller.signal, task => { if (version === selection && !controller.signal.aborted) { connection.value = 'live'; detailError.value = ''; updateTask(task) } })
    .catch(() => { if (!controller.signal.aborted && version === selection) connection.value = 'offline' })
    .finally(() => {
      if (controller.signal.aborted || version !== selection || !selected.value || !taskActive(selected.value.status)) return
      reconnectTimer = setTimeout(async () => {
        try { const task = await getTask(id); if (version === selection) updateTask(task) } catch { if (version === selection) detailError.value = '进度连接中断，任务仍在后台。可点击恢复连接。' }
        if (version === selection) { connection.value = 'reconnecting'; connect(id, version) }
      }, 5000)
    })
}
function closeDetail() { ++selection; disconnect(); selected.value = null; detailLoading.value = false; detailError.value = '' }
async function stopTask() {
  if (!selected.value || busy.value) return
  busy.value = true; const id = selected.value.taskId
  try { const task = await cancelTask(id); if (selected.value?.taskId === id) { disconnect(); updateTask(task) } } catch { detailError.value = '取消失败，请刷新任务状态后重试。' } finally { busy.value = false }
}
const retryKeys = new Map<string, string>()
async function retrySelected() {
  if (!selected.value || busy.value) return
  busy.value = true; const id = selected.value.taskId, key = retryKeys.get(id) || crypto.randomUUID(); retryKeys.set(id, key)
  try { const task = await retryTask(id, key); retryKeys.delete(id); await reload(); await selectTask(task.taskId) } catch { detailError.value = '重试提交失败，可以再次提交相同请求。' } finally { busy.value = false }
}
const listActionBusy = ref(false)
async function handleTaskAction(action: 'open' | 'continue' | 'copy-question' | 'copy-result' | 'cancel' | 'retry', task: AiTask) {
  if (listActionBusy.value) return
  if (action === 'open') { await selectTask(task.taskId); return }
  if (action === 'continue') {
    if (task.taskType !== 'ANALYSIS' || taskActive(task.status)) return
    try { const detail = await getTask(task.taskId); if (detail.result) emit('continue', detail.conversationId); else ElMessage.warning('该任务没有可继续的对话') }
    catch { ElMessage.warning('读取任务详情失败') }
    return
  }
  if (action === 'copy-question') {
    let question = task.question || ''
    if (!question) { try { question = (await getTask(task.taskId)).question || '' } catch { ElMessage.warning('读取任务问题失败') } }
    if (question) await copy(question); else ElMessage.warning('该任务没有可复制的问题')
    return
  }
  if (action === 'copy-result') {
    let content = task.content || task.result?.content || ''
    if (!content) { try { const detail = await getTask(task.taskId); content = detail.content || detail.result?.content || '' } catch { ElMessage.warning('读取任务结果失败') } }
    if (content) await copy(content); else ElMessage.warning('该任务暂无可复制的结果')
    return
  }
  listActionBusy.value = true
  try {
    if (action === 'cancel') {
      const updated = await cancelTask(task.taskId)
      const index = tasks.value.findIndex(item => item.taskId === task.taskId)
      if (index >= 0) tasks.value[index] = updated
      if (selected.value?.taskId === task.taskId) { disconnect(); selected.value = updated }
      ElMessage.success('任务已取消')
    } else {
      const key = retryKeys.get(task.taskId) || crypto.randomUUID(); retryKeys.set(task.taskId, key)
      const retried = await retryTask(task.taskId, key); retryKeys.delete(task.taskId)
      await reload(); await selectTask(retried.taskId)
    }
  } catch { ElMessage.error(action === 'cancel' ? '取消失败，请刷新任务状态后重试' : '重试提交失败，可以再次提交相同请求') }
  finally { listActionBusy.value = false }
}
const composerOpen = ref(false), submitting = ref(false), submitError = ref('')
const form = reactive<CreateTask>({ title: '', question: '', retrievalMode: 'FUSED', provider: 'LOCAL', taskType: 'ANALYSIS' })
const formWorkspace = computed(() => workspaces.value.find(w => w.workspaceId === form.workspaceId))
watch(() => [form.workspaceId, form.taskType, formWorkspace.value?.context], () => { if (formWorkspace.value?.context) { form.provider = 'LOCAL'; form.taskType = 'ANALYSIS' } else if (form.taskType === 'PLAN') form.provider = 'CLOUD' })
watch(composerOpen, open => { if (open) { form.workspaceId = workspaceId.value; submitError.value = '' } })
let submission: { payload: string; key: string } | undefined
async function submitTask() {
  if (submitting.value || !form.question.trim()) return
  const payload = { ...form, question: form.question.trim(), title: form.title.trim() || form.question.trim().slice(0, 40) }, fingerprint = JSON.stringify(payload)
  if (submission?.payload !== fingerprint) submission = { payload: fingerprint, key: crypto.randomUUID() }
  submitting.value = true; submitError.value = ''
  try { const task = await createTask(payload, submission.key); submission = undefined; composerOpen.value = false; form.question = ''; form.title = ''; updateTask(task); await selectTask(task.taskId) }
  catch { submitError.value = '提交失败，任务目标已保留。重试会沿用请求标识，避免重复创建。' }
  finally { submitting.value = false }
}
function startFrom(question: string) { form.question = question; composerOpen.value = true }
const workspaceEditor = ref(false), editingWorkspaceId = ref<number>(), savingWorkspace = ref(false), workspaceError = ref('')
const workspaceForm = reactive({ name: '', context: '' })
function editWorkspace(space?: AiWorkspace) { editingWorkspaceId.value = space?.workspaceId; workspaceForm.name = space?.name || ''; workspaceForm.context = space?.context || ''; workspaceError.value = ''; workspaceEditor.value = true }
const workspaceMenu = ref<{ x: number; y: number; workspace?: AiWorkspace } | null>(null)
const workspaceMenuElement = ref<HTMLElement>()
let workspaceMenuOpener: HTMLElement | null = null
function openWorkspaceMenu(event: MouseEvent) {
  const width = 210, height = activeWorkspace.value ? 100 : 60
  const rect = event.currentTarget instanceof HTMLElement ? event.currentTarget.getBoundingClientRect() : undefined
  const clientX = event.type === 'click' && rect ? rect.right : event.clientX
  const clientY = event.type === 'click' && rect ? rect.bottom : event.clientY
  workspaceMenuOpener = event.currentTarget instanceof HTMLElement ? event.currentTarget : null
  workspaceMenu.value = { x: Math.max(8, Math.min(clientX, window.innerWidth - width - 8)), y: Math.max(8, Math.min(clientY, window.innerHeight - height - 8)), workspace: activeWorkspace.value }
  void nextTick(() => workspaceMenuElement.value?.querySelector<HTMLElement>('[role="menuitem"]')?.focus())
}
function closeWorkspaceMenu() { workspaceMenu.value = null; void nextTick(() => workspaceMenuOpener?.focus()) }
function onWorkspaceMenuKeydown(event: KeyboardEvent) {
  const items = [...(workspaceMenuElement.value?.querySelectorAll<HTMLElement>('[role="menuitem"]') || [])]
  const index = items.indexOf(document.activeElement as HTMLElement)
  if (event.key === 'Escape') { event.preventDefault(); closeWorkspaceMenu(); return }
  if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    items[(index + (event.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length]?.focus()
  }
}
function startTaskInWorkspace(space?: AiWorkspace) { workspaceId.value = space?.workspaceId; form.workspaceId = space?.workspaceId; composerOpen.value = true }
async function persistWorkspace() {
  if (savingWorkspace.value || !workspaceForm.name.trim()) return
  savingWorkspace.value = true; workspaceError.value = ''
  try { const saved = await saveWorkspace({ ...workspaceForm }, editingWorkspaceId.value); workspaceId.value = saved.workspaceId; workspaceEditor.value = false; await reload() }
  catch { workspaceError.value = '保存失败，编辑内容已保留。' } finally { savingWorkspace.value = false }
}
const actions = ref<TaskAction[]>([]), acknowledged = reactive<Record<string, boolean>>({})
const actionForm = reactive({ operation: '', workOrderId: undefined as number | undefined, reason: '' })
const actionOptions = computed(() => [
  ...(selected.value?.plan && can('admin:ai:plan-confirm') ? [{ value: 'PLAN_CONFIRM', label: '采纳排产建议' }] : []),
  ...(can('admin:work-order:pause') ? [{ value: 'WORK_ORDER_PAUSE', label: '暂停工单' }] : []),
  ...(can('admin:work-order:resume') ? [{ value: 'WORK_ORDER_RESUME', label: '恢复工单' }] : [])
])
watch(actionOptions, options => { if (!options.some(o => o.value === actionForm.operation)) actionForm.operation = options[0]?.value || '' })
async function loadActions(id: string, version = selection) { try { const result = await listActions(id); if (version === selection) actions.value = result } catch { if (version === selection) detailError.value = '审批记录加载失败，请重新打开详情。' } }
async function prepareAction() {
  if (!selected.value || busy.value) return
  busy.value = true; const id = selected.value.taskId, version = selection
  try { const action = await previewAction(id, { ...actionForm }); if (version === selection) actions.value.unshift(action) }
  catch { detailError.value = '操作预览失败，请检查权限、工单 ID 和当前状态。' } finally { busy.value = false }
}
async function approve(action: TaskAction) {
  if (!selected.value || !acknowledged[action.actionId] || busy.value) return
  busy.value = true; const id = selected.value.taskId, version = selection
  try { await confirmAction(id, action.actionId); if (version === selection) { const task = await getTask(id); if (version === selection) updateTask(task); await loadActions(id, version); ElMessage.success('操作确认已保存') } }
  catch { if (version === selection) { acknowledged[action.actionId] = false; detailError.value = '确认未成功。权限或工单可能已变化，请核对状态，必要时重新生成预览。' } }
  finally { busy.value = false }
}
const preview = ref<TaskArtifact | null>(null)
async function copy(text: string) { try { await navigator.clipboard.writeText(text); ElMessage.success('已复制') } catch { ElMessage.warning('复制失败，请在预览中选择文本复制') } }
function exportArtifact(artifact: TaskArtifact) {
  const json = ['GRAPH', 'PLAN'].includes(artifact.kind), url = URL.createObjectURL(new Blob([artifact.content], { type: json ? 'application/json;charset=utf-8' : 'text/markdown;charset=utf-8' }))
  const link = document.createElement('a'); link.href = url; link.download = artifact.title.replace(/[<>:"/\\|?*]/g, '_') + (json ? '.json' : '.md'); link.click(); setTimeout(() => URL.revokeObjectURL(url), 1000)
}
function exportReport() { if (selected.value) exportArtifact({ artifactId: 'export', kind: 'REPORT', title: selected.value.title, content: `# ${selected.value.title}\n\n任务：${selected.value.taskId}\n状态：${taskLabels[selected.value.status] || selected.value.status}\n\n${selected.value.content || ''}\n\n## 引用来源\n${sources.value.map(s => '- ' + s).join('\n')}` }) }
function modeLabel(mode: string) { return ({ RAG: '文档 RAG', GRAPHRAG: '图谱 GraphRAG', FUSED: '融合检索' } as Record<string, string>)[mode] || mode }
function operationLabel(operation: string) { return ({ PLAN_CONFIRM: '采纳建议', WORK_ORDER_PAUSE: '暂停工单', WORK_ORDER_RESUME: '恢复工单' } as Record<string, string>)[operation] || operation }
function formatTime(date?: string) { return date ? new Date(date).toLocaleString('zh-CN', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' }) : '' }
watch(() => props.active, active => { if (!active) disconnect(); else { reload(); if (selected.value && taskActive(selected.value.status)) selectTask(selected.value.taskId) } })
onMounted(() => {
  if (workspaceSurface.value) {
    updateEvidenceLayout(workspaceSurface.value.getBoundingClientRect().width)
    if (typeof ResizeObserver !== 'undefined') {
      layoutObserver = new ResizeObserver(entries => updateEvidenceLayout(entries[0].contentRect.width))
      layoutObserver.observe(workspaceSurface.value)
    }
  }
  reload(); listTimer = setInterval(() => { if (props.active && !loading.value) reload() }, 12000) })
onBeforeUnmount(() => { layoutObserver?.disconnect(); disposed = true; ++selection; disconnect(); if (listTimer) clearInterval(listTimer) })
</script>
<style scoped lang="scss" src="./workspace.scss" />
