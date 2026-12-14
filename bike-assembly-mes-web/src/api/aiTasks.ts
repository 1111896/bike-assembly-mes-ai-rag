import request, { authenticatedFetch } from './request'
import { consumeSse } from '@/utils/sse'
import type { AiConversationMessage, AiPlanSuggestion, AiRetrievalMode, AiWorkflowRunStep } from './ai'

const BASE = '/admin/ai'
export interface AiWorkspace { workspaceId: number; name: string; context: string; updatedAt: string }
export interface TaskArtifact { artifactId: string; title: string; kind: 'REPORT' | 'SOURCES' | 'GRAPH' | 'PLAN'; content: string }
export interface AiTask {
  taskId: string; workspaceId?: number; conversationId: number; title: string; question?: string
  contextSnapshot?: string; retrievalMode: AiRetrievalMode; provider: 'LOCAL' | 'CLOUD'; taskType: 'ANALYSIS' | 'PLAN'
  status: string; content?: string; errorMessage?: string; parentTaskId?: string
  createdAt: string; updatedAt: string; startedAt?: string; finishedAt?: string
  steps?: AiWorkflowRunStep[]; result?: AiConversationMessage; plan?: AiPlanSuggestion; artifacts?: TaskArtifact[]
}
export interface CreateTask { workspaceId?: number; title: string; question: string; retrievalMode: AiRetrievalMode; provider: 'LOCAL' | 'CLOUD'; taskType: 'ANALYSIS' | 'PLAN' }
export interface TaskAction { actionId: string; operation: string; target: string; impact: string; reason: string; expectedVersion?: number; expectedStatus?: string; status: string; confirmedAt?: string; resultJson?: string }
export const taskActive = (status: string) => ['QUEUED', 'RUNNING'].includes(status)
export const taskLabels: Record<string, string> = { QUEUED: '排队中', RUNNING: '执行中', COMPLETED: '已完成', NEEDS_REVIEW: '待审查', CANCELLED: '已取消', FAILED: '失败', DEGRADED: '部分来源缺失', NO_EVIDENCE: '依据不足', FALLBACK: '规则摘要' }
export const listWorkspaces = () => request.get<AiWorkspace[]>(`${BASE}/workspaces`)
export const saveWorkspace = (data: { name: string; context: string }, id?: number) => id ? request.put<AiWorkspace>(`${BASE}/workspaces/${id}`, data) : request.post<AiWorkspace>(`${BASE}/workspaces`, data)
export const listTasks = () => request.get<AiTask[]>(`${BASE}/tasks`)
export const getTask = (id: string) => request.get<AiTask>(`${BASE}/tasks/${id}`)
export const createTask = (data: CreateTask, key: string) => request.post<AiTask>(`${BASE}/tasks`, data, { headers: { 'Idempotency-Key': key } })
export const retryTask = (id: string, key: string) => request.post<AiTask>(`${BASE}/tasks/${id}/retry`, {}, { headers: { 'Idempotency-Key': key } })
export const cancelTask = (id: string) => request.post<AiTask>(`${BASE}/tasks/${id}/cancel`)
export const listActions = (id: string) => request.get<TaskAction[]>(`${BASE}/tasks/${id}/actions`)
export const previewAction = (id: string, data: { operation: string; workOrderId?: number; reason: string }) => request.post<TaskAction>(`${BASE}/tasks/${id}/actions/preview`, data)
export const confirmAction = (id: string, actionId: string) => request.post<TaskAction>(`${BASE}/tasks/${id}/actions/${actionId}/confirm`)
export async function watchTask(id: string, signal: AbortSignal, onSnapshot: (task: AiTask) => void) {
  const response = await authenticatedFetch(`${BASE}/tasks/${id}/events`, { method: 'GET', signal, headers: { Accept: 'text/event-stream' } })
  if (!response.ok || !response.headers.get('content-type')?.includes('text/event-stream')) throw new Error('任务事件连接暂不可用')
  await consumeSse(response, (event, data) => { if (event === 'snapshot') onSnapshot(data) })
}
