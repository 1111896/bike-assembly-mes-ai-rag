/**
 * 离线待提交队列 — V3.3。
 * 写操作在网络恢复后可手动同步。
 */

import { ref } from 'vue'

export interface OfflineTask {
  requestId: string
  userId: number | null
  businessType: string
  requestUrl: string
  method: 'POST' | 'PUT' | 'DELETE'
  payload: Record<string, unknown>
  createTime: number
  retryCount: number
  lastError: string | null
  status: 'pending' | 'syncing' | 'failed'
}

const QUEUE_KEY = '__offline_queue__'
const MAX_RETRY = 3

const tasks = ref<OfflineTask[]>([])
const pendingCount = ref(0)

/** 加载队列 */
export function loadQueue(): void {
  try {
    const raw = uni.getStorageSync(QUEUE_KEY)
    tasks.value = raw ? JSON.parse(raw) : []
    pendingCount.value = tasks.value.filter(t => t.status === 'pending').length
  } catch { tasks.value = [] }
}

/** 入队 */
export function enqueue(task: Omit<OfflineTask, 'requestId' | 'createTime' | 'retryCount' | 'lastError' | 'status'>): void {
  const newTask: OfflineTask = {
    ...task,
    requestId: `${Date.now()}_${Math.random().toString(36).slice(2, 8)}`,
    createTime: Date.now(),
    retryCount: 0,
    lastError: null,
    status: 'pending',
  }
  tasks.value.unshift(newTask)
  pendingCount.value++
  saveQueue()
}

/** 移除成功的任务 */
export function removeTask(requestId: string): void {
  tasks.value = tasks.value.filter(t => t.requestId !== requestId)
  pendingCount.value = tasks.value.filter(t => t.status === 'pending').length
  saveQueue()
}

/** 标记失败 */
export function markFailed(requestId: string, error: string): void {
  const task = tasks.value.find(t => t.requestId === requestId)
  if (task) {
    task.retryCount++
    task.lastError = error
    task.status = task.retryCount >= MAX_RETRY ? 'failed' : 'pending'
    pendingCount.value = tasks.value.filter(t => t.status === 'pending').length
    saveQueue()
  }
}

/** 获取待同步任务 */
export function getPendingTasks(): OfflineTask[] {
  return tasks.value.filter(t => t.status === 'pending')
}

/** 清空当前用户队列 */
export function clearUserQueue(): void {
  tasks.value = []
  pendingCount.value = 0
  saveQueue()
}

function saveQueue(): void {
  try { uni.setStorageSync(QUEUE_KEY, JSON.stringify(tasks.value)) } catch { /* ignore */ }
}

export { tasks, pendingCount }
