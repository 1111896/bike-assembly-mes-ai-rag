import request, { authenticatedFetch } from './request'
import { idempotencyKey } from '@/utils/idempotencyKey'
import { consumeSse } from '@/utils/sse'

const BASE = '/admin/ai'

export interface AiQueryRequest {
  question: string
  days?: number
  sessionId?: string
  retrievalMode?: AiRetrievalMode
  provider?: 'LOCAL' | 'CLOUD'
  maxTokens?: number
}

export interface AiModelStatus {
  available: boolean
  message: string
  embeddingModel: string
  cloudModel: string
  cloudConfigured: boolean
  embeddingDimensions?: number
  localChatModel?: string
  localChatConfigured?: boolean
  localChatAvailable?: boolean
  localChatMessage?: string
  pgvectorEnabled?: boolean
  pgvectorAvailable?: boolean
  pgvectorDocumentCount?: number
  pgvectorChunkCount?: number
  pgvectorMessage?: string
  neo4jEnabled?: boolean
  neo4jAvailable?: boolean
  neo4jEntityCount?: number
  neo4jRelationCount?: number
  neo4jMessage?: string
}

export interface AiLlmSettings {
  baseUrl: string
  model: string
  enabled: boolean
  hasApiKey: boolean
  configured: boolean
}

export interface SaveAiLlmSettingsRequest {
  baseUrl: string
  model: string
  apiKey?: string
}

export type AiRetrievalMode = 'RAG' | 'GRAPHRAG' | 'FUSED'
export interface KnowledgeGraphNode {
  id: string
  name: string
  type: string
  source?: string
}
export interface KnowledgeGraphEdge {
  relationId?: string
  source: string
  target: string
  sourceName?: string
  targetName?: string
  type: string
  documentSource?: string
  evidence?: string
  reviewStatus?: string
  scope?: string
}

export interface AiGraphHealth {
  enabled: boolean
  neo4jReachable: boolean
  extractionAvailable: boolean
  privateExtractionAvailable: boolean
  entityCount?: number
  relationCount?: number
  status: 'READY' | 'DEGRADED' | 'DISABLED' | 'UNAVAILABLE' | string
  message: string
  privateScopeMessage: string
}

export interface AiGraphSearchResult {
  context: string
  sources: string[]
  nodes: KnowledgeGraphNode[]
  edges: KnowledgeGraphEdge[]
  status: 'READY' | 'EMPTY' | 'DISABLED' | 'UNAVAILABLE' | 'ERROR' | 'NOT_REQUESTED' | string
  message: string
}

export type MesGraphKind = 'BOM' | 'ROUTE' | 'WORK_ORDER'
export interface MesGraphQueryResult {
  status: 'READY' | 'EMPTY' | 'UNAVAILABLE' | 'ERROR' | string
  message: string
  nodes: KnowledgeGraphNode[]
  edges: KnowledgeGraphEdge[]
}

export interface AiGraphSyncResult {
  itemCount: number
  bomCount: number
  routeCount: number
  processCount: number
  equipmentCount: number
  workOrderCount: number
  inspectionCount: number
  defectCount: number
  graphNodes: number
  graphRelations: number
  syncedAt: string
}

export interface AiQueryResult {
  requestId?: string
  available: boolean
  answer?: string
  model?: string
  sources?: string[]
  citations?: string[]
  dataScope?: string
  dataTimeRange?: string
  fallback?: boolean
  message?: string
  graphNodes?: KnowledgeGraphNode[]
  graphEdges?: KnowledgeGraphEdge[]
}

export interface AiConversation {
  conversationId: number
  title: string
  retrievalMode: AiRetrievalMode
  workflowVersionId: number
  workflowVersion?: number
  workflowDefinition?: AiWorkflowDefinition
  createdAt?: string
  updatedAt?: string
  messages?: AiConversationMessage[]
}

export interface AiConversationMessage {
  messageId: number
  role: 'USER' | 'ASSISTANT'
  content: string
  retrievalMode: AiRetrievalMode
  workflowVersionId: number
  status: string
  sources: string[]
  graphNodes: KnowledgeGraphNode[]
  graphEdges: KnowledgeGraphEdge[]
  runSteps: AiWorkflowRunStep[]
  createdAt?: string
}

export interface AiWorkflowNode {
  id: string
  type: string
  config?: Record<string, unknown>
  position?: { x: number; y: number }
}

export interface AiWorkflowDefinition {
  nodes: AiWorkflowNode[]
  edges: string[][]
}

export interface AiWorkflowVersion {
  workflowVersionId: number
  name: string
  retrievalMode: AiRetrievalMode
  version: number
  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED'
  definition: AiWorkflowDefinition
  createdAt?: string
  publishedAt?: string
}

export interface AiWorkflowRunStep {
  nodeId: string
  stepCode: string
  stepName: string
  status: string
  resultCount?: number
  detail?: string
  durationMs?: number
  sourceRefs?: string[]
  startedAt?: string
  finishedAt?: string
}

export async function streamAiConversation(id: number, data: AiQueryRequest, key: string, onEvent: (event: string, data: any) => void) {
  const response = await authenticatedFetch(BASE + '/conversations/' + id + '/messages/stream', {
    method: 'POST', headers: { 'Content-Type': 'application/json', 'Idempotency-Key': key }, body: JSON.stringify(data)
  })
  if (!response.ok || !response.headers.get('content-type')?.includes('text/event-stream')) {
    const error = await response.json().catch(() => ({}))
    throw new Error(error.msg || error.message || '问答请求失败')
  }
  let completed = false
  await consumeSse(response, (event, payload) => {
    if (event === 'error') throw new Error(payload.message || '工作流执行失败')
    if (event === 'completed') completed = true
    onEvent(event, payload)
  })
  if (!completed) throw new Error('连接已中断，回答可能仍在生成，请刷新会话历史')
}

export function listAiConversations() {
  return request.get<AiConversation[]>(`${BASE}/conversations`)
}

export function getAiConversation(id: number) {
  return request.get<AiConversation>(`${BASE}/conversations/${id}`)
}

export function createAiConversation(retrievalMode: AiRetrievalMode) {
  return request.post<AiConversation>(`${BASE}/conversations`, { retrievalMode })
}

export function renameAiConversation(id: number, title: string) {
  return request.put<void>(`${BASE}/conversations/${id}`, { title })
}

export function deleteAiConversation(id: number) {
  return request.delete<void>(`${BASE}/conversations/${id}`)
}

export function askAiConversation(id: number, data: AiQueryRequest) {
  return request.post<AiConversationMessage>(`${BASE}/conversations/${id}/messages`, data, {
    timeout: 120000
  })
}

export function listAiWorkflows(all = false) {
  return request.get<AiWorkflowVersion[]>(`${BASE}/workflows`, { params: all ? { all: true } : undefined })
}

export function saveAiWorkflowDraft(data: Pick<AiWorkflowVersion, 'name' | 'retrievalMode' | 'definition'>) {
  return request.post<AiWorkflowVersion>(`${BASE}/workflows/drafts`, data)
}

export function validateAiWorkflow(data: Pick<AiWorkflowVersion, 'name' | 'retrievalMode' | 'definition'>) {
  return request.post<{ valid: boolean; errors: string[] }>(`${BASE}/workflows/validate`, data)
}

export function publishAiWorkflow(id: number) {
  return request.post<AiWorkflowVersion>(`${BASE}/workflows/${id}/publish`)
}

export function restoreAiWorkflow(id: number) {
  return request.post<AiWorkflowVersion>(`${BASE}/workflows/${id}/restore`)
}

export interface AiStreamStatus {
  requestId: string
  sessionId: string
  status: 'ACCEPTED' | 'STREAMING' | 'COMPLETED' | 'FAILED' | 'CANCELLED'
  content: string
  sequence: number
  dataScope?: string
  dataTimeRange?: string
  model?: string
  fallback?: boolean
  sources?: string[]
  message?: string
  graphNodes?: KnowledgeGraphNode[]
  graphEdges?: KnowledgeGraphEdge[]
}

export interface AiKnowledgeFile {
  documentId: number
  name: string
  scope: 'PUBLIC' | 'PRIVATE'
  mimeType?: string
  size?: number
  chunkCount?: number
  indexStatus: string
  indexedAt?: string
  errorMessage?: string
  taskId?: string
}

export interface AiPlanSuggestion {
  planId: string
  status: string
  summary?: string
  affectedOrders?: string[]
  priorityOrder?: string[]
  constraints?: string[]
  resourceConstraints?: string[]
  materialConstraints?: string[]
  riskLevel: string
  riskBasis?: string
  dataTimeRange?: string
  sources?: string[]
  inputSummary?: string
  model?: string
  requestId?: string
  sessionId?: string
  createdAt?: string
}

export interface AiKnowledgeTask {
  taskId: string
  status: 'QUEUED' | 'RUNNING' | 'INDEXED' | 'COMPLETED' | 'FAILED'
  operation?: string
  documentId?: number
  previousDocumentId?: number
  scope?: 'PUBLIC' | 'PRIVATE'
  source?: string
  scannedFiles: number
  filesChanged: number
  filesSkipped: number
  filesDeleted: number
  chunksIndexed: number
  chunksTotal: number
  failures: string[]
  message?: string
  createdAt?: string
  startedAt?: string
  finishedAt?: string
}

export interface AiKnowledgeIndexResult {
  vectorStoreEnabled: boolean
  vectorStoreStatus?: 'ENABLED' | 'NOT_CONFIGURED' | 'UNAVAILABLE'
  knowledgePath: string
  scannedFiles: number
  indexedFiles?: number
  failedFiles?: number
  filesChanged: number
  filesSkipped: number
  filesDeleted: number
  chunksIndexed: number
  chunksTotal: number
  lastTaskId?: string
  lastTaskStatus?: AiKnowledgeTask['status']
  failures: string[]
  indexedAt?: string
  message?: string
}

export function queryAi(data: AiQueryRequest) {
  return request.post<AiQueryResult>(`${BASE}/query`, data)
}

export function getAiModels() {
  return request.get<AiModelStatus>(`${BASE}/models`)
}

export function getAiLlmSettings() {
  return request.get<AiLlmSettings>(`${BASE}/models/llm-settings`)
}

export function saveAiLlmSettings(data: SaveAiLlmSettingsRequest) {
  return request.put<AiLlmSettings>(`${BASE}/models/llm-settings`, data)
}

export function testAiEmbedding() {
  return request.post<number>(`${BASE}/models/test-embedding`)
}

export function testAiLocalChat() {
  return request.post<AiModelStatus>(`${BASE}/models/test-local`, undefined, { timeout: 130000 })
}

export function testAiLlm() {
  return request.post<string>(`${BASE}/models/test-llm`, undefined, { timeout: 25000 })
}

export function searchAiGraph(q: string, scope: 'ALL' | 'PUBLIC' | 'PRIVATE' = 'ALL') {
  return request.get<AiGraphSearchResult>(
    `${BASE}/graph/search`, { params: { q, scope } }
  )
}

export function getAiGraphHealth() {
  return request.get<AiGraphHealth>(`${BASE}/graph/health`)
}

export function syncAiMesGraph() {
  return request.post<AiGraphSyncResult>(`${BASE}/graph/sync-mes`)
}

export function queryMesGraph(kind: MesGraphKind, id: number) {
  const paths: Record<MesGraphKind, string> = {
    BOM: `/admin/graph/bom/${id}`,
    ROUTE: `/admin/graph/route/${id}`,
    WORK_ORDER: `/admin/graph/work-order/${id}`
  }
  return request.get<MesGraphQueryResult>(paths[kind])
}

export function getAiGraphReviewQueue() {
  return request.get<KnowledgeGraphEdge[]>(`${BASE}/graph/review-queue`)
}

export function reviewAiGraphRelation(relationId: string, status: 'APPROVED' | 'REJECTED') {
  return request.put<void>(`${BASE}/graph/relations/${encodeURIComponent(relationId)}/review`, { status })
}

export function getAiKnowledgeStatus() {
  return request.get<AiKnowledgeIndexResult>(`${BASE}/knowledge/status`)
}

export function indexAiKnowledge(maxChars = 1200, overlapChars = 160) {
  return request.post<AiKnowledgeTask>(`${BASE}/knowledge/index`, null, {
    params: { maxChars, overlapChars }
  })
}

export function getAiKnowledgeTask(taskId: string) {
  return request.get<AiKnowledgeTask>(`${BASE}/knowledge/tasks/${encodeURIComponent(taskId)}`)
}

export function retryAiKnowledgeTask(taskId: string) {
  return request.post<AiKnowledgeTask>(`${BASE}/knowledge/tasks/${encodeURIComponent(taskId)}/retry`)
}

export function listAiKnowledgeFiles(scope?: 'PUBLIC' | 'PRIVATE') {
  return request.get<AiKnowledgeFile[]>(`${BASE}/knowledge/files`, { params: scope ? { scope } : undefined })
}

export function uploadAiKnowledgeFile(file: File, scope: 'PUBLIC' | 'PRIVATE') {
  const body = new FormData()
  body.append('file', file)
  const action = `ai-knowledge-upload:${scope}:${file.name}:${file.size}:${file.lastModified}`
  return request.post<AiKnowledgeFile>(`${BASE}/knowledge/files`, body, {
    params: { scope },
    headers: { 'Content-Type': 'multipart/form-data', 'Idempotency-Key': idempotencyKey.getOrCreate(action) }
  }).then(result => { idempotencyKey.clear(action); return result })
}

export function replaceAiKnowledgeFile(documentId: number, file: File) {
  const body = new FormData()
  body.append('file', file)
  const action = `ai-knowledge-replace:${documentId}:${file.name}:${file.size}:${file.lastModified}`
  return request.put<AiKnowledgeFile>(`${BASE}/knowledge/files/${documentId}`, body, {
    headers: { 'Content-Type': 'multipart/form-data', 'Idempotency-Key': idempotencyKey.getOrCreate(action) }
  }).then(result => { idempotencyKey.clear(action); return result })
}

export function retryAiKnowledgeFile(documentId: number) {
  return request.post<AiKnowledgeFile>(`${BASE}/knowledge/files/${documentId}/retry`)
}

export function deleteAiKnowledgeFile(documentId: number) {
  return request.delete<void>(`${BASE}/knowledge/files/${documentId}`)
}

export function downloadAiKnowledgeFile(documentId: number) {
  return request.exportBlob(`${BASE}/knowledge/files/${documentId}/download`)
}

export function startAiStream(data: AiQueryRequest) {
  const action = `ai-stream:${data.question}:${data.days ?? 7}:${data.retrievalMode ?? 'RAG'}:${data.provider ?? 'CLOUD'}:${data.maxTokens ?? 300}`
  const key = idempotencyKey.getOrCreate(action)
  return request.post<{ requestId: string }>(`${BASE}/stream`, data, {
    headers: { 'Idempotency-Key': key }
  }).then(result => {
    idempotencyKey.clear(action)
    return result
  })
}

export function getAiStreamStatus(requestId: string) {
  return request.get<AiStreamStatus>(`${BASE}/stream/${encodeURIComponent(requestId)}`)
}

export function cancelAiStream(requestId: string) {
  return request.delete<void>(`${BASE}/stream/${encodeURIComponent(requestId)}`)
}

export function createPlan(data: AiQueryRequest) {
  return request.post<AiPlanSuggestion>(`${BASE}/plans`, data)
}

export function confirmPlan(planId: string) {
  const action = `ai-plan-confirm:${planId}`
  return request.post<AiPlanSuggestion>(`${BASE}/plans/${encodeURIComponent(planId)}/confirm`, null, {
    headers: { 'Idempotency-Key': idempotencyKey.getOrCreate(action) }
  }).then(result => {
    idempotencyKey.clear(action)
    return result
  })
}

/** AI 质检分析：质检不合格原因与建议（未配置 Key 时返回降级提示） */
export function analyzeDefect(inspectionId: number) {
  return request.post(`${BASE}/defect-analysis`, { inspectionId })
}
