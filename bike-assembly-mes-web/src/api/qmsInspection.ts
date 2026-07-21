import request from './request'
import type { PageResult, QmsInspection } from '@/types/api'

const BASE = '/admin/qms-inspection'

export function getQmsInspectionList(params?: Record<string, unknown>) {
  return request.get<PageResult<QmsInspection>>(`${BASE}/list`, { params })
}

export function getQmsInspectionById(id: number) {
  return request.get(`${BASE}/${id}`)
}

// ==================== V3.4 状态转换操作 ====================

/** 录入检验结果：待检(0) → 已录入(1) */
export function enterInspectionResult(id: number, data: QmsInspection) {
  return request.put(`${BASE}/${id}/result`, data)
}

/** 确认质检：已录入(1) → 已确认(2)，联动更新工序质检状态 */
export function confirmInspection(id: number) {
  return request.put(`${BASE}/${id}/confirm`)
}
