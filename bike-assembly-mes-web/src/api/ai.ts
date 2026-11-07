import request from './request'
import { idempotencyKey } from '@/utils/idempotencyKey'

const BASE = '/admin/ai'

export interface AiQueryRequest {
  question: string
  days?: number
  sessionId?: string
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
  status: 'QUEUED' | 'RUNNING' | 'COMPLETED' | 'FAILED'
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

export function startAiStream(data: AiQueryRequest) {
  const action = `ai-stream:${data.question}:${data.days ?? 7}`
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
