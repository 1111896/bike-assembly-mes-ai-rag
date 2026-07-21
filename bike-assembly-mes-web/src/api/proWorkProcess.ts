import request from './request'
import type { PageResult, ProWorkProcess } from '@/types/api'

const BASE = '/admin/pro-work-process'

export function getProWorkProcessList(params?: Record<string, unknown>) {
  return request.get<PageResult<ProWorkProcess>>(`${BASE}/list`, { params })
}

export function getProWorkProcessById(id: number) {
  return request.get(`${BASE}/${id}`)
}

export function createProWorkProcess(data: ProWorkProcess) {
  return request.post(BASE, data)
}

export function updateProWorkProcess(id: number, data: ProWorkProcess) {
  return request.put(`${BASE}/${id}`, data)
}

export function deleteProWorkProcess(id: number) {
  return request.delete(`${BASE}/${id}`)
}

// ==================== V3.4 状态转换操作（支持幂等键） ====================

// qcPassWorkProcess / qcFailWorkProcess 已废弃：
// 所有质检判定必须通过质检单确认流程（/admin/qms-inspection/{id}/confirm）

/** [幂等保护] 传递 idempotencyKey 防止重复提交 */
export function reworkStartWorkProcess(id: number, idempotencyKey?: string) {
  return request.put(`${BASE}/${id}/rework-start`, null, {
    headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined
  })
}

/** [幂等保护] 传递 idempotencyKey 防止重复提交 */
export function reworkCompleteWorkProcess(id: number, reportQty?: number, idempotencyKey?: string) {
  return request.put(`${BASE}/${id}/rework-complete`, null, {
    params: { reportQty },
    headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined
  })
}

export function skipWorkProcess(id: number, remark?: string) {
  return request.put(`${BASE}/${id}/skip`, null, { params: { remark } })
}

export function cancelWorkProcess(id: number, remark?: string) {
  return request.put(`${BASE}/${id}/cancel`, null, { params: { remark } })
}
