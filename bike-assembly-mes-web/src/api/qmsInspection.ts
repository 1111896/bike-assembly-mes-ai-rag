import request from './request'
import type { PageResult, QmsInspection } from '@/types/api'

const BASE = '/admin/qms-inspection'

export function getQmsInspectionList(params?: Record<string, unknown>) {
  return request.get<PageResult<QmsInspection>>(`${BASE}/list`, { params })
}

export function getQmsInspectionById(id: number) {
  return request.get(`${BASE}/${id}`)
}

/** 录入质检结果请求体（后端 QmsInspectionDTO 子集，检验人/时间由后端自动填充） */
export interface EnterInspectionResultPayload {
  result: string
  detailsJson?: string
  inspectionTime?: string
}

// ==================== 质检状态机操作（幂等保护） ====================
// 注意：通用 CRUD（新增/编辑/删除）已禁止。
// 质检单由工序报工自动生成，管理端只保留"录入结果"和"确认"两个状态机命令。

/** [幂等保护] 录入检验结果：待检(0) → 已录入(1) */
export function enterInspectionResult(id: number, data: EnterInspectionResultPayload, idempotencyKey?: string) {
  return request.put(`${BASE}/${id}/result`, data, {
    headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined
  })
}

/** [幂等保护] 确认质检：已录入(1) → 已确认(2)，联动更新工序质检状态 */
export function confirmInspection(id: number, idempotencyKey?: string) {
  return request.put(`${BASE}/${id}/confirm`, null, {
    headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined
  })
}
