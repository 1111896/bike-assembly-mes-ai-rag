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

// ==================== V3.4 状态转换操作 ====================

export function qcPassWorkProcess(id: number, qcNote?: string) {
  return request.put(`${BASE}/${id}/qc-pass`, null, { params: { qcNote } })
}

export function qcFailWorkProcess(id: number, qcNote?: string) {
  return request.put(`${BASE}/${id}/qc-fail`, null, { params: { qcNote } })
}

export function reworkStartWorkProcess(id: number) {
  return request.put(`${BASE}/${id}/rework-start`)
}

export function reworkCompleteWorkProcess(id: number, reportQty?: number) {
  return request.put(`${BASE}/${id}/rework-complete`, null, { params: { reportQty } })
}

export function skipWorkProcess(id: number, remark?: string) {
  return request.put(`${BASE}/${id}/skip`, null, { params: { remark } })
}

export function cancelWorkProcess(id: number, remark?: string) {
  return request.put(`${BASE}/${id}/cancel`, null, { params: { remark } })
}
