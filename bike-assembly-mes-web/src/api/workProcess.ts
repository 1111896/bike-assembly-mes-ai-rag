import http from '@/utils/request'
import type { WorkProcessVO } from '@/types/workProcess'

/**
 * 工序流转 API — 调用 /app/pro-work-process 端点。
 */

/**
 * 获取全部工序流转记录（非分页，返回纯数组）。
 * scope=mine 返回当前用户的记录，scope=all 返回全部（需权限）。
 */
export function getWorkProcessListApi(scope: string = 'mine'): Promise<WorkProcessVO[]> {
  return http.get<WorkProcessVO[]>(`/app/pro-work-process/list?scope=${encodeURIComponent(scope)}`, { showLoading: false })
}

/**
 * 获取单条工序流转记录详情。
 */
export function getWorkProcessDetailApi(id: number): Promise<WorkProcessVO> {
  return http.get<WorkProcessVO>(`/app/pro-work-process/${id}`, { showLoading: false })
}

// ==================== 状态机操作 (V3.5 — 幂等保护) ====================

/** [幂等保护] 传递 idempotencyKey 防止重复提交 */
export function startWorkProcessApi(id: number, idempotencyKey?: string): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(`/app/pro-work-process/${id}/start`, {}, {
    showLoading: true,
    loadingText: '开始中...',
    header: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
  })
}

/** [幂等保护] 传递 idempotencyKey 防止重复提交 */
export function reportWorkProcessApi(id: number, reportQty: number, qcResultNote?: string, idempotencyKey?: string): Promise<WorkProcessVO> {
  let url = `/app/pro-work-process/${id}/report?reportQty=${encodeURIComponent(reportQty)}`
  if (qcResultNote) {
    url += `&qcResultNote=${encodeURIComponent(qcResultNote)}`
  }
  return http.put<WorkProcessVO>(url, {}, {
    showLoading: true,
    loadingText: '报工中...',
    header: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
  })
}

/** 报工完成（无需质检），已废弃，请使用统一报工接口 */
export function reportCompleteWorkProcessApi(id: number, reportQty: number): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(
    `/app/pro-work-process/${id}/report-complete?reportQty=${encodeURIComponent(reportQty)}`,
    {},
    { showLoading: true, loadingText: '报工中...' }
  )
}

/** [幂等保护] 传递 idempotencyKey 防止重复提交 */
export function reworkStartWorkProcessApi(id: number, idempotencyKey?: string): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(`/app/pro-work-process/${id}/rework-start`, {}, {
    showLoading: true,
    loadingText: '发起返工...',
    header: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
  })
}

/** [幂等保护] 传递 idempotencyKey 防止重复提交 */
export function reworkCompleteWorkProcessApi(id: number, idempotencyKey?: string): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(
    `/app/pro-work-process/${id}/rework-complete`,
    {},
    {
      showLoading: true,
      loadingText: '返工完成...',
      header: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    }
  )
}
