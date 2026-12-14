<template>
  <div class="workbench" @keydown.esc="mobileRail = false">
    <aside id="ai-workspace-rail" ref="navigationRail" class="conversation-rail" :class="{ 'mobile-open': mobileRail }" :role="mobileRail ? 'dialog' : undefined" :aria-modal="mobileRail ? true : undefined" aria-label="工作台导航与对话历史" @keydown.tab="keepNavigationFocus">
      <div class="rail-brand"><span class="copilot-mark" aria-hidden="true">M</span><strong>MES 工作空间</strong></div>
      <span class="rail-section-label">工作</span>
      <AiNavigation :items="navigation" :active="activeView === 'trace' ? 'chat' : activeView" @navigate="navigate" />
      <div class="rail-history" v-show="activeView === 'chat'">
      <button class="new-chat" type="button" :disabled="sending || creating" @click="newChat"><el-icon><Plus /></el-icon>新对话<span>＋</span></button>
      <label class="history-search"><el-icon><Search /></el-icon><input v-model="historySearch" aria-label="搜索对话" placeholder="搜索对话" type="search" /></label>
      <div class="rail-heading"><span>最近对话</span><span>{{ filteredConversations.length }}</span></div>
      <div class="conversation-list" v-loading="conversationLoading">
        <div v-for="item in filteredConversations" :key="item.conversationId" class="conversation-item" :class="{ active: current?.conversationId === item.conversationId }">
          <button class="conversation-open" type="button" :disabled="sending || creating" :title="item.title || '新建对话'" :aria-current="current?.conversationId === item.conversationId ? 'true' : undefined" @click="openConversation(item.conversationId)">
            <el-icon><ChatDotRound /></el-icon><span class="conversation-copy"><strong>{{ item.title || '新建对话' }}</strong><small>{{ modeLabel(item.retrievalMode) }} · {{ relativeTime(item.updatedAt) }}</small></span>
          </button>
          <el-dropdown trigger="click" :disabled="sending || creating" @command="(command: string) => conversationCommand(command, item)">
            <button class="more-button" type="button" :disabled="sending || creating" :aria-label="'管理对话：' + (item.title || '新建对话')"><el-icon><MoreFilled /></el-icon></button>
            <template #dropdown><el-dropdown-menu><el-dropdown-item command="rename">重命名</el-dropdown-item><el-dropdown-item command="delete" divided>删除对话</el-dropdown-item></el-dropdown-menu></template>
          </el-dropdown>
        </div>
        <div v-if="historyError" class="rail-empty" role="alert">{{ historyError }}<button type="button" @click="refreshConversations">重新加载</button></div>
        <p v-else-if="!conversationLoading && !filteredConversations.length" class="rail-empty">{{ historySearch ? '没有找到匹配的对话' : '你的灵感，从第一句开始' }}</p>
      </div>
      </div>
      <button class="rail-tool" type="button" @click="openDrawer('knowledge')"><el-icon><Collection /></el-icon>我的知识库<el-icon><ArrowRight /></el-icon></button>
      <button v-if="activeView !== 'chat'" class="rail-assistant-entry" type="button" @click="navigate('chat')"><span class="rail-assistant-avatar"><XinglanArt variant="avatar" /></span><span><strong>星澜助手</strong><small>查资料 · 看业务</small></span><el-icon><ArrowRight /></el-icon></button><div class="rail-footer"><el-icon><Lock /></el-icon><span>会话仅自己可见</span></div>
    </aside>
    <button v-if="mobileRail" class="mobile-rail-backdrop" tabindex="-1" aria-label="关闭导航" @click="mobileRail = false" />
    <div class="mobile-workspace-bar"><button ref="navigationTrigger" type="button" aria-label="打开工作台导航" :aria-expanded="mobileRail" aria-controls="ai-workspace-rail" @click="mobileRail = !mobileRail"><el-icon><Operation /></el-icon></button><strong>{{ navigation.find(item => item.key === activeView)?.label || '执行轨迹' }}</strong><span>MES</span></div>
    <AiWorkspacePanel v-show="activeView === 'workspace' || activeView === 'tasks'" :view="activeView === 'tasks' ? 'tasks' : 'workspace'" :active="activeView === 'workspace' || activeView === 'tasks'" @continue="continueTask" />
    <main v-show="activeView === 'chat'" class="main-stage">
      <header class="stage-header">
        <div class="stage-title"><span class="stage-dot" /><h1 :title="current?.title">{{ current?.title || '星澜 · 对话' }}</h1><span class="stage-mode">{{ current ? modeLabel(current.retrievalMode) : '业务与知识' }}</span></div>
        <div class="header-actions">
          <XinglanCompanion :welcome="isEmpty" :busy="sending || creating || openingConversation" :outcome="mascotOutcome" :drawer-open="drawerOpen" :suggestions="suggestions" @suggest="fillQuestion" />
          <el-button v-if="current" text title="执行轨迹" aria-label="打开执行轨迹" @click="openDrawer('trace')"><el-icon><Operation /></el-icon><span>执行轨迹</span></el-button>
        </div>
      </header>
      <section class="chat-layout" :class="{ 'is-empty': isEmpty }" v-loading="openingConversation">
        <div class="chat-column">
          <section v-if="isEmpty" class="welcome-state" aria-labelledby="welcome-title">
            <div class="welcome-copy"><span class="welcome-kicker">MES / 生产现场</span><h2 id="welcome-title">今天，先处理<br /><em>哪件事？</em></h2><p>从质量、工单、库存或设备开始查询。</p></div>
          </section>
          <div v-else ref="messageList" class="message-list" role="log" aria-label="对话消息" :aria-busy="sending" @scroll="trackScroll">
            <article v-for="message in messages" :key="message.messageId" class="message-row" :class="`message-${message.role.toLowerCase()}`">
              <div class="message-avatar" :class="message.role === 'ASSISTANT' ? `tone-${message.retrievalMode.toLowerCase()}` : 'avatar-user'">
                <XinglanArt v-if="message.role === 'ASSISTANT'" variant="avatar"><template #fallback><el-icon><component :is="modeIcon(message.retrievalMode)" /></el-icon></template></XinglanArt>
                <el-icon v-else><UserFilled /></el-icon>
              </div>
              <div class="message-body">
                <div class="message-meta"><strong>{{ message.role === 'ASSISTANT' ? '星澜' : '你' }}</strong><span v-if="message.role === 'ASSISTANT'" class="assistant-mode">{{ modeLabel(message.retrievalMode) }}</span><time>{{ formatTime(message.createdAt) }}</time><el-tag v-if="message.role === 'ASSISTANT'" size="small" :type="statusType(message.status)">{{ statusLabel(message.status) }}</el-tag></div>
                <TaskReport v-if="message.role === 'ASSISTANT'" class="message-report" :content="message.content || ''" /><div v-else class="message-content">{{ message.content }}</div>
                <button v-if="message.role === 'ASSISTANT' && message.content" class="copy-answer" type="button" @click="copyAnswer(message.content)"><el-icon><CopyDocument /></el-icon>复制回答</button>
                <details v-if="message.role === 'ASSISTANT' && message.runSteps?.length" class="trace-details">
                  <summary><span><el-icon><Operation /></el-icon>执行轨迹</span><span class="trace-summary">{{ completedSteps(message.runSteps) }}/{{ message.runSteps.length }} 步完成</span></summary>
                  <div class="trace-list">
                    <div v-for="(step, index) in message.runSteps" :key="`${message.messageId}-${step.stepCode}`" class="trace-step" :class="`step-${step.status.toLowerCase()}`">
                      <span class="step-index">{{ String(index + 1).padStart(2, '0') }}</span><span class="step-main"><strong>{{ step.stepName }}</strong><small>{{ step.detail || step.status }}</small></span>
                      <span class="step-metric">{{ step.resultCount != null ? step.resultCount + ' 项 · ' : '' }}{{ step.durationMs != null ? step.durationMs + ' ms' : statusLabel(step.status) }}</span>
                    </div>
                  </div>
                </details>
                <details v-if="message.role === 'ASSISTANT' && (message.sources?.length || message.graphEdges?.length || ['PERMISSION_DENIED', 'NO_EVIDENCE', 'FAILED', 'DEGRADED', 'FALLBACK'].includes(message.status))" class="evidence-details">
                  <summary><span><el-icon><Link /></el-icon>回答依据</span><span class="trace-summary">{{ message.sources?.length || 0 }} 个来源 · {{ message.graphEdges?.length || 0 }} 条关系</span></summary>
                  <div v-if="message.graphNodes?.length" class="graph-entities"><span v-for="node in message.graphNodes" :key="node.id">{{ node.name }}<small>{{ node.type }}</small></span></div><ul v-if="message.sources?.length" class="source-list"><li v-for="source in message.sources" :key="source"><el-icon><Document /></el-icon>{{ source }}</li></ul>
                  <div v-if="message.graphEdges?.length" class="relation-list"><div v-for="edge in message.graphEdges" :key="edge.relationId || `${edge.source}-${edge.target}`"><strong>{{ edge.sourceName || edge.source }}</strong><span>{{ edge.type }}</span><strong>{{ edge.targetName || edge.target }}</strong><small>{{ edge.evidence || edge.documentSource }}</small></div></div>
                  <p v-if="message.role === 'ASSISTANT' && ['PERMISSION_DENIED', 'NO_EVIDENCE', 'FAILED'].includes(message.status)" class="evidence-empty">{{ message.status === 'PERMISSION_DENIED' ? '当前账号没有访问该类 MES 数据的权限。' : message.status === 'FAILED' ? '工作流执行失败；请查看上方轨迹和服务状态。' : '当前未找到可核实的 MES 数据或文档依据，可能是没有相关记录或资料尚未索引。' }}</p>
                  <p v-else-if="message.role === 'ASSISTANT' && ['DEGRADED', 'FALLBACK'].includes(message.status)" class="evidence-degraded">{{ message.status === 'DEGRADED' ? '部分检索源执行失败或不可用，当前答案只依据已成功返回的来源。' : '模型不可用，当前展示的是本地规则摘要。' }}</p>
                </details>
              </div>
            </article>
            <div v-if="sending" class="thinking-row"><span class="thinking-indicator"><i /><i /><i /></span><span>{{ currentStage || '正在组织检索流程' }}</span></div>

          </div>
          <div class="composer-area">
            <div class="composer-wrap" :class="{ 'is-busy': sending || creating }">
              <div class="composer"><el-input ref="composerInput" v-model="draftQuestion" type="textarea" :autosize="{ minRows: 2, maxRows: 6 }" maxlength="2000" aria-label="输入你的问题" placeholder="描述你要查阅或分析的问题，例如：最近哪些工序的质量异常较多？" :disabled="creating || openingConversation" @keydown="handleComposerKey" /></div>
              <div class="composer-toolbar">
                <div class="composer-options">
                  <el-select v-model="selectedMode" class="mode-select" size="small" :disabled="!!current || creating || sending" aria-label="选择智能体"><el-option v-for="agent in agents" :key="agent.mode" :label="agent.label" :value="agent.mode" /></el-select>
                  <span class="option-divider" />
                  <el-select v-model="provider" class="provider-select" size="small" :disabled="sending || creating" aria-label="选择回答模型"><el-option label="本地模型" value="LOCAL" /><el-option label="云端模型 · 公开依据" value="CLOUD" /></el-select>
                </div>
                <el-button class="send-button" type="primary" :disabled="!draftQuestion.trim() || sending || creating || openingConversation" :loading="sending || creating" aria-label="发送问题" @click="sendMessage"><el-icon v-if="!sending && !creating"><ArrowUp /></el-icon></el-button>
              </div>
            </div>
            <div class="composer-foot"><span><el-icon><Lock /></el-icon>只读查询 · 回答可追溯</span><span>Enter 发送 · Shift + Enter 换行</span></div>
            <p class="answer-note">AI 回答仅供参考，请结合来源与业务记录核实</p>
          </div>
          <div v-if="isEmpty" class="suggestion-row" aria-label="常见问题">
            <span class="suggestion-heading">常见问题</span>
            <button v-for="(question, index) in suggestions" :key="question" type="button" :disabled="creating" @click="draftQuestion = question; composerInput?.focus()"><span class="suggestion-index">0{{ index + 1 }}</span><span>{{ question }}</span><el-icon><TopRight /></el-icon></button>
          </div>
        </div>
      </section>
    </main>
    <section v-show="!['workspace', 'tasks', 'chat'].includes(activeView)" class="tool-stage"><header v-if="drawerSection === 'trace'" class="tool-stage-heading"><div><span>工作空间 / {{ drawerTitles[drawerSection] }}</span><h1>{{ drawerTitles[drawerSection] }}</h1></div><el-button v-if="drawerSection === 'trace'" text @click="navigate('chat')">返回对话<el-icon><ArrowRight /></el-icon></el-button></header><div class="tool-stage-body">
      <section v-if="drawerSection === 'trace' && current" class="run-inspector">
          <p>工作流版本绑定在此对话中；每次回答保留执行轨迹。</p>
          <div class="inspector-mode"><span class="mode-mark" :class="`tone-${current.retrievalMode.toLowerCase()}`"><el-icon><component :is="modeIcon(current.retrievalMode)" /></el-icon></span><div><strong>{{ modeLabel(current.retrievalMode) }}</strong><small>版本 {{ current.workflowVersion || workflowVersion(current.workflowVersionId) || 1 }}</small></div></div>
          <div class="inspector-stages"><div v-for="step in latestSteps" :key="step.stepCode" class="inspector-step"><span class="inspector-check" :class="'state-' + step.status.toLowerCase()">{{ step.status === 'COMPLETED' ? '✓' : step.status === 'RUNNING' ? '…' : '!' }}</span><div><strong>{{ step.stepName }}</strong><small>{{ step.detail || statusLabel(step.status) }}</small><small v-if="step.sourceRefs?.length" class="trace-refs">来源标识：{{ step.sourceRefs.join('、') }}</small></div><span>{{ step.resultCount != null ? step.resultCount + ' 项' : '' }}<br v-if="step.resultCount != null && step.durationMs != null" />{{ step.durationMs != null ? step.durationMs + ' ms' : '' }}</span></div></div>
          <WorkflowCanvas v-if="current.workflowDefinition" :key="current.conversationId" :model-value="current.workflowDefinition" :run-steps="latestSteps" /><div class="inspector-note"><el-icon><CircleCheck /></el-icon><span>权限过滤为系统强制节点，模型无法访问或修改超出当前账号范围的数据。</span></div>

      </section>
      <section v-show="drawerSection === 'workflow'" class="workflow-section">
        <header class="workflow-heading"><div><h2>工作流编排</h2><p>调整受限节点的执行路径。权限校验始终保留，已发布版本不会被草稿覆盖。</p></div><div class="workflow-controls"><el-select v-model="editMode" aria-label="选择工作流类型" @change="loadWorkflowForMode"><el-option v-for="agent in agents" :key="agent.mode" :label="agent.label" :value="agent.mode" /></el-select><el-tag :type="selectedWorkflow?.status === 'PUBLISHED' ? 'success' : 'warning'">{{ selectedWorkflow?.status === 'PUBLISHED' ? `已发布 v${selectedWorkflow.version}` : selectedWorkflow ? `草稿 v${selectedWorkflow.version}` : '未加载' }}</el-tag></div></header>
        <div v-if="!canManage" class="workflow-readonly"><el-icon><Lock /></el-icon><div><strong>流程仅管理员可编辑</strong><span>你仍可在对话页选择已发布的 RAG、GraphRAG 或融合工作流。</span></div></div>
        <div v-if="canManage" class="canvas-version-note"><span>{{ workflowDirty ? '有未保存的更改' : '当前版本配置' }}</span><span>连接决定执行路径 · 分支在生成前汇合</span></div>
        <WorkflowCanvas :key="editMode" v-model="draftDefinition" :editable="canManage" />
        <template v-if="canManage">
          <div class="workflow-bottom"><div class="validation-box" :class="validation?.valid ? 'valid' : 'invalid'"><el-icon><component :is="validation?.valid ? CircleCheck : WarningFilled" /></el-icon><div><strong>{{ validation?.valid ? '流程校验通过' : validation ? '流程需要修正' : '尚未校验' }}</strong><small>{{ validation?.valid ? '节点连接完整，权限和引用检查均已保留' : validation?.errors?.join(' · ') || '保存前会由服务端校验节点与连线' }}</small></div></div><div class="workflow-actions"><el-button :loading="validating" @click="validateDraft">校验流程</el-button><el-button :loading="savingWorkflow" @click="saveDraft">保存草稿</el-button><el-button type="primary" :loading="publishing" :disabled="!selectedWorkflow" @click="publishDraft">保存并发布</el-button></div></div>
          <section class="workflow-history"><div><h3>版本记录</h3><p>发布新版本后，已有对话继续使用原版本。</p></div><div class="version-list"><div v-for="item in modeVersions" :key="item.workflowVersionId" class="version-row"><span class="version-number">v{{ item.version }}</span><span class="version-name"><strong>{{ item.name }}</strong><small>{{ item.status === 'PUBLISHED' ? '当前发布版本' : item.status === 'ARCHIVED' ? '历史版本' : '编辑中草稿' }}</small></span><el-tag size="small" :type="item.status === 'PUBLISHED' ? 'success' : item.status === 'DRAFT' ? 'warning' : 'info'">{{ item.status }}</el-tag><el-button v-if="item.status === 'ARCHIVED'" size="small" text @click="restoreVersion(item)">恢复为草稿</el-button></div></div></section>
        </template>
      </section>

      <section v-show="drawerSection === 'knowledge'" class="knowledge-section">
        <header class="workflow-heading"><div><h2>知识文件</h2><p>管理个人资料与系统公共资料。文件更新后会重新建立检索索引。</p></div><div class="file-actions"><el-select v-if="canManage" v-model="uploadScope" aria-label="文件范围"><el-option label="个人私有" value="PRIVATE" /><el-option label="系统公共" value="PUBLIC" /></el-select><input ref="fileInput" class="hidden-input" type="file" accept=".md,.txt,.pdf,.docx,.xlsx,.pptx" @change="handleFileSelected"><el-button type="primary" :loading="fileBusy" @click="fileInput?.click()"><el-icon><Upload /></el-icon>上传资料</el-button></div></header>
        <el-alert v-if="filesError" :title="filesError" type="error" :closable="false" show-icon />
        <el-button v-if="filesError" text @click="refreshFiles">重新加载文件</el-button>
        <div class="knowledge-summary"><span><el-icon><Files /></el-icon><strong>{{ knowledgeFiles.length }}</strong> 个文件</span><span><el-icon><CircleCheck /></el-icon>{{ indexedCount }} 个索引可用</span><span class="summary-note">支持 MD、TXT、PDF、DOCX、XLSX、PPTX</span></div>
        <el-table :data="knowledgeFiles" v-loading="filesLoading" class="knowledge-table" empty-text="还没有知识文件">
          <el-table-column label="资料" min-width="180"><template #default="{ row }"><div class="file-name-cell"><span class="file-kind"><el-icon><Document /></el-icon></span><span><strong>{{ row.name }}</strong><small>{{ formatFileSize(row.size) }} · {{ row.chunkCount || 0 }} 个片段</small><small v-if="row.errorMessage" class="index-error">{{ row.errorMessage }}</small></span></div></template></el-table-column>
          <el-table-column label="范围" width="70"><template #default="{ row }"><el-tag size="small" :type="row.scope === 'PUBLIC' ? 'success' : 'info'">{{ row.scope === 'PUBLIC' ? '公共' : '个人' }}</el-tag></template></el-table-column>
          <el-table-column label="索引状态" width="90"><template #default="{ row }"><span class="index-state" :class="`index-${row.indexStatus.toLowerCase()}`"><i />{{ row.indexStatus }}</span></template></el-table-column>
          <el-table-column label="更新时间" width="120"><template #default="{ row }"><span :title="row.indexedAt">{{ formatTime(row.indexedAt) || '—' }}</span></template></el-table-column>
          <el-table-column label="操作" width="145" fixed="right"><template #default="{ row }"><div class="file-row-actions"><el-button link aria-label="下载" @click="downloadFile(row)"><el-icon><Download /></el-icon></el-button><el-button v-if="row.indexStatus === 'FAILED' && (row.scope === 'PRIVATE' || canManage)" link type="warning" aria-label="重试索引" @click="retryFileIndex(row.documentId)"><el-icon><Refresh /></el-icon></el-button><el-button v-if="row.scope === 'PRIVATE' || canManage" link aria-label="替换文件" @click="replaceFile(row.documentId)"><el-icon><Edit /></el-icon></el-button><el-button v-if="row.scope === 'PRIVATE' || canManage" link type="danger" aria-label="删除" @click="deleteFile(row.documentId)"><el-icon><Delete /></el-icon></el-button></div></template></el-table-column>
        </el-table>
        <div class="knowledge-footer"><el-icon><InfoFilled /></el-icon>私人文件只在本机模型处理；云端模型遇到私人依据时会自动拦截。</div>
      </section>

      <GraphExplorer v-if="drawerSection === 'graph'" embedded />
      <div v-if="toolsVisited" v-show="drawerSection === 'tools'" class="service-tools"><header class="workflow-heading"><div><h2>服务设置</h2><p>查看模型与检索服务状态，管理连接和业务工具。</p></div></header><slot name="tools" /></div>
    </div></section>
  </div>
</template>

<script setup lang="ts">
import { computed, defineAsyncComponent, defineComponent, h, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowRight, ArrowUp, CopyDocument, Search, Setting, ChatDotRound, CircleCheck, Collection, Connection, Cpu, DataAnalysis, Delete, Document, Download, Edit, Files, InfoFilled, Link, Lock, MoreFilled, Operation, Plus, Share, TopRight, Upload, UserFilled, WarningFilled } from '@element-plus/icons-vue'
import WorkflowCanvas from './WorkflowCanvas.vue'
import AiNavigation from './AiNavigation.vue'
import TaskReport from './TaskReport.vue'
import AiWorkspacePanel from './AiWorkspacePanel.vue'
import XinglanArt from './XinglanArt.vue'
import XinglanCompanion from './XinglanCompanion.vue'
import { useUserStore } from '@/stores/user'
import {
  streamAiConversation, createAiConversation, deleteAiConversation, deleteAiKnowledgeFile, downloadAiKnowledgeFile, retryAiKnowledgeFile,
  listAiConversations, listAiKnowledgeFiles, listAiWorkflows, publishAiWorkflow,
  renameAiConversation, replaceAiKnowledgeFile, restoreAiWorkflow, saveAiWorkflowDraft,
  uploadAiKnowledgeFile, validateAiWorkflow,
  type AiConversation, type AiConversationMessage, type AiKnowledgeFile, type AiRetrievalMode,
  type AiWorkflowDefinition, type AiWorkflowVersion
} from '@/api/ai'

type WorkspaceView = 'workspace' | 'tasks' | 'chat' | 'knowledge' | 'workflow' | 'graph' | 'tools' | 'trace'
const activeView = ref<WorkspaceView>('workspace')
const mobileRail = ref(false)
const navigationRail = ref<HTMLElement>()
const navigationTrigger = ref<HTMLButtonElement>()
function navigationControls() {
  return Array.from(navigationRail.value?.querySelectorAll<HTMLElement>('button:not(:disabled), input:not(:disabled), [tabindex="0"]') || [])
    .filter(element => element.getClientRects().length > 0)
}
watch(mobileRail, async open => {
  await nextTick()
  if (open) (navigationRail.value?.querySelector<HTMLElement>('[aria-current="page"]') || navigationControls()[0])?.focus()
  else navigationTrigger.value?.focus()
})
function keepNavigationFocus(event: KeyboardEvent) {
  if (!mobileRail.value) return
  const controls = navigationControls()
  const first = controls[0], last = controls[controls.length - 1]
  if ((event.shiftKey && document.activeElement === first) || (!event.shiftKey && document.activeElement === last)) {
    event.preventDefault()
    ;(event.shiftKey ? last : first)?.focus()
  }
}
const navigation: { key: WorkspaceView; label: string; icon: typeof Collection }[] = [
  { key: 'workspace', label: '工作区', icon: DataAnalysis }, { key: 'tasks', label: '任务', icon: Operation },
  { key: 'chat', label: '对话', icon: ChatDotRound }, { key: 'knowledge', label: '知识库', icon: Collection },
  { key: 'workflow', label: '工作流', icon: Connection }, { key: 'graph', label: '图谱', icon: Share }, { key: 'tools', label: '服务', icon: Setting }
]
function navigate(key: string) {
  if (!navigation.some(item => item.key === key)) return
  const view = key as WorkspaceView
  activeView.value = view; mobileRail.value = false; drawerOpen.value = false
  if (!['workspace', 'tasks', 'chat'].includes(view)) openDrawer(view as DrawerSection)
}
async function continueTask(id: number) { navigate('chat'); await refreshConversations(); await openConversation(id) }
const userStore = useUserStore()
const canManage = computed(() => userStore.permissions.includes('*:*:*') || userStore.permissions.includes('admin:ai:knowledge-manage'))
const agents = [
  { mode: 'RAG' as const, label: '文档问答', description: '从规程、表格和知识文件检索答案', foot: '文档片段 · 引用溯源', icon: Document },
  { mode: 'GRAPHRAG' as const, label: '关系探索', description: '沿着物料、工序、工单与质检关系推理', foot: 'Neo4j · 实体关系图谱', icon: Share },
  { mode: 'FUSED' as const, label: '综合分析', description: '联合文档、关系图谱与只读 MES 数据', foot: '多源上下文 · 综合回答', icon: Connection }
]
const canAskWith = (...permissions: string[]) => userStore.permissions.includes('*:*:*') || permissions.some(permission => userStore.permissions.includes(permission))
const suggestions = computed(() => [
  'MES 系统里的工序和工单有什么区别？',
  ...(canAskWith('admin:inspection:view', 'admin:defect:view') ? ['返工完成后为什么要再次质检？'] : []),
  ...(canAskWith('admin:inspection:view', 'admin:defect:view') ? ['最近哪些工序的质量异常较多？'] : [])
])
const conversations = ref<AiConversation[]>([])
const conversationLoading = ref(false)
const current = ref<AiConversation | null>(null)
const messages = ref<AiConversationMessage[]>([])
type DrawerSection = 'trace' | 'knowledge' | 'workflow' | 'graph' | 'tools'
const drawerOpen = ref(false)
const drawerSection = ref<DrawerSection>('knowledge')
const toolsVisited = ref(false)
const GraphExplorer = defineAsyncComponent({
  loader: () => import('./graph.vue'),
  delay: 150,
  timeout: 20000,
  loadingComponent: defineComponent({
    setup: () => () => h('div', { role: 'status', 'aria-live': 'polite', style: 'padding:24px;color:#68716b' }, '正在加载知识图谱…')
  }),
  errorComponent: defineComponent({
    setup: () => () => h('div', {
      role: 'alert',
      style: 'padding:24px;border:1px solid #e4b4a9;background:#fff8f6;color:#743a2d;border-radius:6px'
    }, [
      h('p', { style: 'margin:0 0 12px' }, '知识图谱模块加载失败。刷新页面后会重新获取最新前端文件。'),
      h('button', {
        type: 'button',
        style: 'padding:7px 12px;border:1px solid #b96854;background:#fff;color:#743a2d;border-radius:4px;cursor:pointer',
        onClick: () => window.location.reload()
      }, '刷新页面重试')
    ])
  }),
  onError(error, retry, fail, attempts) {
    if (attempts < 2) retry()
    else fail()
  }
})
const drawerTitles: Record<DrawerSection, string> = { trace: '执行轨迹', knowledge: '知识库', workflow: '工作流', graph: '知识图谱', tools: '服务与工具' }
const drawerWidth = computed(() => ({ trace: '360px', knowledge: '640px', workflow: '860px', graph: '860px', tools: '980px' })[drawerSection.value])
const selectedMode = ref<AiRetrievalMode>('RAG')
const creating = ref(false)
const openingConversation = ref(false)
const historySearch = ref('')
const historyError = ref('')
const filesError = ref('')
const filteredConversations = computed(() => conversations.value.filter(item => (item.title || '新建对话').toLowerCase().includes(historySearch.value.trim().toLowerCase())))
const isEmpty = computed(() => !current.value || !messages.value.length)
const composerInput = ref<{ focus: () => void }>()
const canAutoScroll = ref(true)
function openDrawer(section: DrawerSection) {
  activeView.value = section; mobileRail.value = false
  drawerSection.value = section
  if (section === 'knowledge') void refreshFiles()
  if (section === 'tools') toolsVisited.value = true
  drawerOpen.value = true
}
function newChat() {
  activeView.value = 'chat'; mobileRail.value = false; drawerOpen.value = false
  if (sending.value || creating.value) return
  ++openSequence
  current.value = null
  messages.value = []
  draftQuestion.value = ''
  openingConversation.value = false
  mascotOutcome.value = 'idle'
  nextTick(() => composerInput.value?.focus())
}
function fillQuestion(question: string) {
  if (sending.value || creating.value || openingConversation.value) return
  draftQuestion.value = question
  nextTick(() => composerInput.value?.focus())
}
function trackScroll() {
  const element = messageList.value
  if (element) canAutoScroll.value = element.scrollHeight - element.scrollTop - element.clientHeight < 100
}
function handleComposerKey(event: KeyboardEvent) {
  if (event.key === 'Enter' && !event.shiftKey && !event.ctrlKey && !event.altKey && !event.metaKey && !event.isComposing && event.keyCode !== 229) {
    event.preventDefault()
    void sendMessage()
  }
}
async function copyAnswer(content: string) {
  try { await navigator.clipboard.writeText(content); ElMessage.success('回答已复制') }
  catch { ElMessage.warning('无法复制，请选中文本手动复制') }
}
const draftQuestion = ref('')
const sending = ref(false)
const mascotOutcome = ref<'idle' | 'success' | 'error' | 'notice'>('idle')
function showMascotResult(status?: string) {
  mascotOutcome.value = status === 'COMPLETED' ? 'success' : ['FAILED', 'UNAVAILABLE'].includes(status || '') ? 'error' : status && status !== 'RUNNING' ? 'notice' : 'idle'
}
const currentStage = ref('')
const messageList = ref<HTMLElement>()
const allWorkflows = ref<AiWorkflowVersion[]>([])
const editMode = ref<AiRetrievalMode>('RAG')
const selectedWorkflow = ref<AiWorkflowVersion | null>(null)
const draftDefinition = ref<AiWorkflowDefinition>({ nodes: [], edges: [] })
const provider = ref<'LOCAL' | 'CLOUD'>('LOCAL')
let openSequence = 0
const workflowDirty = computed(() => JSON.stringify(draftDefinition.value) !== JSON.stringify(selectedWorkflow.value?.definition))
const validation = ref<{ valid: boolean; errors: string[] } | null>(null)
const validating = ref(false)
const savingWorkflow = ref(false)
const publishing = ref(false)

const knowledgeFiles = ref<AiKnowledgeFile[]>([])
const filesLoading = ref(false)
const fileBusy = ref(false)
const uploadScope = ref<'PRIVATE' | 'PUBLIC'>('PRIVATE')
const fileInput = ref<HTMLInputElement>()
const replaceId = ref<number | null>(null)
const latestSteps = computed(() => [...messages.value].reverse().find(message => message.role === 'ASSISTANT')?.runSteps || [])
const indexedCount = computed(() => knowledgeFiles.value.filter(file => file.indexStatus === 'INDEXED').length)
const modeVersions = computed(() => allWorkflows.value.filter(item => item.retrievalMode === editMode.value).sort((a, b) => b.version - a.version))
let filePollTimer = 0

onMounted(async () => {
  await Promise.all([refreshConversations(), refreshWorkflows(), refreshFiles()])
})
watch(messages, async () => { await nextTick(); if (canAutoScroll.value) messageList.value?.scrollTo({ top: messageList.value.scrollHeight, behavior: 'auto' }) }, { deep: true })
onBeforeUnmount(() => window.clearTimeout(filePollTimer))

async function refreshConversations() {
  conversationLoading.value = true
  historyError.value = ''
  try { conversations.value = await listAiConversations() }
  catch { historyError.value = '无法读取对话历史，请重试' }
  finally { conversationLoading.value = false }
}
async function refreshWorkflows() {
  try { allWorkflows.value = await listAiWorkflows(canManage.value) }
  catch { allWorkflows.value = [] }
  loadWorkflowForMode(editMode.value)
}
async function refreshFiles() {
  filesLoading.value = true
  filesError.value = ''
  try { knowledgeFiles.value = await listAiKnowledgeFiles() }
  catch { filesError.value = '无法读取知识文件，请重试' }
  finally {
    filesLoading.value = false
    window.clearTimeout(filePollTimer)
    if (knowledgeFiles.value.some(file => ['PENDING', 'RUNNING'].includes(file.indexStatus))) {
      filePollTimer = window.setTimeout(() => { void refreshFiles() }, 1500)
    }
  }
}
async function createConversation(mode: AiRetrievalMode) {
  if (creating.value || sending.value) return
  creating.value = true
  try {
    const item = await createAiConversation(mode)
    conversations.value = [item, ...conversations.value]
    current.value = item
    messages.value = item.messages || []
    selectedMode.value = mode
    canAutoScroll.value = true
    await nextTick()
    composerInput.value?.focus()
  } catch (error) { mascotOutcome.value = 'error'; ElMessage.error(error instanceof Error ? error.message : '创建对话失败，请重试') }
  finally { creating.value = false }
}
async function openConversation(id: number) {
  activeView.value = 'chat'; mobileRail.value = false; drawerOpen.value = false
  if (creating.value || sending.value) return
  const sequence = ++openSequence
  mascotOutcome.value = 'idle'
  openingConversation.value = true
  try {
    const item = await importConversation(id)
    if (sequence !== openSequence) return
    current.value = item
    selectedMode.value = item.retrievalMode
    messages.value = item.messages || []
    draftQuestion.value = ''
    canAutoScroll.value = true
    await nextTick()
    messageList.value?.scrollTo({ top: messageList.value.scrollHeight })
  } catch { if (sequence === openSequence) { mascotOutcome.value = 'error'; ElMessage.error('无法打开对话，请重试') } }
  finally { if (sequence === openSequence) openingConversation.value = false }
}
async function importConversation(id: number) {
  const { getAiConversation } = await import('@/api/ai')
  return getAiConversation(id)
}
async function sendMessage() {
  const question = draftQuestion.value.trim()
  if (!question || sending.value || creating.value || openingConversation.value) return
  mascotOutcome.value = 'idle'
  if (!current.value) await createConversation(selectedMode.value)
  if (!current.value) return
  const conversation = current.value
  const id = conversation.conversationId
  sending.value = true
  canAutoScroll.value = true
  currentStage.value = '正在接收问题…'
  const optimisticId = -Date.now()
  const localMessages = messages.value
  localMessages.push({ messageId: optimisticId, role: 'USER', content: question, retrievalMode: conversation.retrievalMode,
    workflowVersionId: conversation.workflowVersionId, status: 'COMPLETED', sources: [], graphNodes: [], graphEdges: [], runSteps: [] })
  draftQuestion.value = ''
  let pending: AiConversationMessage | undefined
  try {
    await streamAiConversation(id, { question, provider: provider.value, days: 7, maxTokens: 1200 }, crypto.randomUUID(), (event, data) => {
      if (event === 'accepted') { pending = data; localMessages.push(data) }
      else if (event === 'step' && pending) {
        const safeStep = { ...data, sourceRefs: data.sourceRefs || [] }
        const index = pending.runSteps.findIndex(step => step.nodeId === safeStep.nodeId)
        const replacement = { ...pending, runSteps: [...pending.runSteps] }
        if (index < 0) replacement.runSteps.push(safeStep); else replacement.runSteps.splice(index, 1, safeStep)
        pending = replacement
        const pendingIndex = localMessages.findIndex(message => message.messageId === pending!.messageId)
        if (pendingIndex >= 0) localMessages.splice(pendingIndex, 1, replacement)
        currentStage.value = data.stepName + (data.status === 'RUNNING' ? '…' : ' · ' + statusLabel(data.status))
      } else if (event === 'delta' && pending) {
        const replacement = { ...pending, content: pending.content + data.text }
        pending = replacement
        const pendingIndex = localMessages.findIndex(message => message.messageId === pending!.messageId)
        if (pendingIndex >= 0) localMessages.splice(pendingIndex, 1, replacement)
      }
      else if (event === 'completed') {
        pending = data
        showMascotResult(data.status)
        const index = localMessages.findIndex(message => message.messageId === data.messageId)
        if (index < 0) localMessages.push(data); else localMessages.splice(index, 1, data)
      }
      if (current.value?.conversationId === id) messages.value = [...localMessages]
    })
    const refreshed = await importConversation(id)
    if (current.value?.conversationId === id) {
      current.value = refreshed; messages.value = refreshed.messages || []
      showMascotResult([...messages.value].reverse().find(message => message.role === 'ASSISTANT')?.status || pending?.status)
    }
  } catch (error) {
    if (!pending || pending.status === 'RUNNING') mascotOutcome.value = 'error'
    ElMessage.error(error instanceof Error ? error.message : '问答失败，请刷新会话查看状态')
    if (current.value?.conversationId === id) {
      const refreshed = await importConversation(id).catch(() => null)
      if (refreshed && current.value?.conversationId === id) { current.value = refreshed; messages.value = refreshed.messages || [] }
    }
  } finally { sending.value = false; currentStage.value = ''; await refreshConversations() }
}

async function conversationCommand(command: string, item: AiConversation) {
  if (sending.value || creating.value) return
  try {
    if (command === 'rename') {
      const { value } = await ElMessageBox.prompt('输入新的对话名称', '重命名对话', { inputValue: item.title, inputValidator: value => !!value.trim() })
      await renameAiConversation(item.conversationId, value.trim())
    } else {
      await ElMessageBox.confirm('删除后会同时移除该对话的消息与运行轨迹。', '删除对话', { type: 'warning' })
      await deleteAiConversation(item.conversationId)
      if (current.value?.conversationId === item.conversationId) { current.value = null; messages.value = [] }
    }
    await refreshConversations()
  } catch (error) {
    if (error !== 'cancel' && error !== 'close') ElMessage.error(error instanceof Error ? error.message : '对话操作失败，请重试')
  }
}

function clone<T>(value: T): T { return JSON.parse(JSON.stringify(value)) }
function loadWorkflowForMode(mode: AiRetrievalMode) {
  selectedWorkflow.value = modeVersions.value.find(item => item.status === 'DRAFT') || modeVersions.value.find(item => item.status === 'PUBLISHED') || null
  const types = ['START', 'PERMISSION_GUARD', 'INTENT_ROUTE', 'MES_READ', ...(mode !== 'GRAPHRAG' ? ['RAG_RETRIEVE'] : []), ...(mode !== 'RAG' ? ['GRAPHRAG_RETRIEVE'] : []), 'LLM_GENERATE', 'CITATION_VALIDATE', 'END']
  const nodes = types.map(type => ({ id: type.toLowerCase(), type }))
  draftDefinition.value = selectedWorkflow.value ? clone(selectedWorkflow.value.definition) : { nodes, edges: nodes.slice(0, -1).map((node, i) => [node.id, nodes[i+1].id]) }
  validation.value = null
}
function payload() { return { name: selectedWorkflow.value?.name || 'MES ' + editMode.value + ' 问答', retrievalMode: editMode.value, definition: clone(draftDefinition.value) } }
watch(draftDefinition, () => { validation.value = null }, { deep: true })
async function validateDraft() {
  validating.value = true
  try { validation.value = await validateAiWorkflow(payload()) }
  finally { validating.value = false }
}
async function saveDraft() {
  savingWorkflow.value = true
  try {
    const result = await saveAiWorkflowDraft(payload())
    selectedWorkflow.value = result
    draftDefinition.value = clone(result.definition)
    allWorkflows.value = await listAiWorkflows(true)
    validation.value = { valid: true, errors: [] }
    ElMessage.success('草稿已保存，当前对话不受影响')
  } finally { savingWorkflow.value = false }
}
async function publishDraft() {
  if (!selectedWorkflow.value) return
  const checked = await validateAiWorkflow(payload())
  validation.value = checked
  if (!checked.valid) return ElMessage.warning('请先修复流程校验错误')
  publishing.value = true
  try {
    const saved = await saveAiWorkflowDraft(payload())
    selectedWorkflow.value = await publishAiWorkflow(saved.workflowVersionId)
    draftDefinition.value = clone(selectedWorkflow.value.definition)
    allWorkflows.value = await listAiWorkflows(true)
    ElMessage.success(`工作流 v${selectedWorkflow.value.version} 已发布`)
  } finally { publishing.value = false }
}
async function restoreVersion(item: AiWorkflowVersion) {
  selectedWorkflow.value = await restoreAiWorkflow(item.workflowVersionId)
  draftDefinition.value = clone(selectedWorkflow.value.definition)
  allWorkflows.value = await listAiWorkflows(true)
  ElMessage.success('已恢复为新草稿')
}

async function handleFileSelected(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  fileBusy.value = true
  try {
    if (replaceId.value) await replaceAiKnowledgeFile(replaceId.value, file)
    else await uploadAiKnowledgeFile(file, uploadScope.value)
    await refreshFiles()
    ElMessage.success('知识文件已更新，索引任务已提交')
  } finally { fileBusy.value = false; replaceId.value = null; input.value = '' }
}
async function retryFileIndex(id: number) {
  await retryAiKnowledgeFile(id)
  await refreshFiles()
  ElMessage.success('文件索引重试任务已提交')
}
function replaceFile(id: number) { replaceId.value = id; fileInput.value?.click() }
async function deleteFile(id: number) { await ElMessageBox.confirm('删除文件会同步清理对应检索索引。', '删除知识文件', { type: 'warning' }); await deleteAiKnowledgeFile(id); await refreshFiles() }
async function downloadFile(file: AiKnowledgeFile) { const response = await downloadAiKnowledgeFile(file.documentId); const url = URL.createObjectURL(response.data); const anchor = document.createElement('a'); anchor.href = url; anchor.download = file.name; anchor.click(); URL.revokeObjectURL(url) }
function formatFileSize(value?: number) { if (value == null) return '大小未知'; if (value < 1024) return `${value} B`; if (value < 1048576) return `${(value / 1024).toFixed(1)} KB`; return `${(value / 1048576).toFixed(1)} MB` }
function modeLabel(mode: string) { return mode === 'GRAPHRAG' ? 'GraphRAG' : mode === 'FUSED' ? '融合分析' : 'RAG 文档' }
function modeIcon(mode: string) { return mode === 'GRAPHRAG' ? Share : mode === 'FUSED' ? Connection : Document }
function statusLabel(status: string) { return ({ RUNNING: '生成中', COMPLETED: '已完成', FALLBACK: '规则摘要', PERMISSION_DENIED: '无权限', NO_EVIDENCE: '依据不足', FAILED: '执行失败', EMPTY: '无匹配', UNAVAILABLE: '服务不可用', DEGRADED: '部分依据缺失', SKIPPED: '已跳过' } as Record<string, string>)[status] || status }
function statusType(status: string) { return ['FAILED', 'UNAVAILABLE', 'PERMISSION_DENIED'].includes(status) ? 'danger' : ['FALLBACK', 'NO_EVIDENCE', 'EMPTY', 'DEGRADED'].includes(status) ? 'warning' : status === 'RUNNING' ? 'primary' : 'info' }
function workflowVersion(id?: number) { return allWorkflows.value.find(item => item.workflowVersionId === id)?.version }
function completedSteps(steps: AiConversationMessage['runSteps']) { return steps.filter(step => ['COMPLETED', 'EMPTY', 'FALLBACK', 'DEGRADED', 'FAILED', 'UNAVAILABLE', 'SKIPPED'].includes(step.status)).length }
function formatTime(value?: string) { return value ? new Date(value).toLocaleString('zh-CN', { hour: '2-digit', minute: '2-digit', month: 'numeric', day: 'numeric' }) : '' }
function relativeTime(value?: string) { return value ? new Date(value).toLocaleDateString('zh-CN', { month: 'numeric', day: 'numeric' }) : '刚刚' }
</script>

<style scoped lang="scss" src="./workbench.scss" />
