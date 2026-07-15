import http from '@/utils/request'
import type { WorkProcessVO, WorkProcessDTO } from '@/types/workProcess'

/**
 * 工序流转 API — 调用 /app/pro-work-process 端点。
 */

/**
 * 获取全部工序流转记录（非分页，返回纯数组）。
 */
export function getWorkProcessListApi(): Promise<WorkProcessVO[]> {
  return http.get<WorkProcessVO[]>('/app/pro-work-process/list', { showLoading: false })
}

/**
 * 获取单条工序流转记录详情。
 */
export function getWorkProcessDetailApi(id: number): Promise<WorkProcessVO> {
  return http.get<WorkProcessVO>(`/app/pro-work-process/${id}`, { showLoading: false })
}

/**
 * 新建工序报工记录。
 */
export function createWorkProcessApi(data: WorkProcessDTO): Promise<WorkProcessVO> {
  return http.post<WorkProcessVO>('/app/pro-work-process', data as unknown as Record<string, unknown>, {
    showLoading: true,
    loadingText: '提交中...',
  })
}

/**
 * 更新工序报工记录。
 */
export function updateWorkProcessApi(id: number, data: WorkProcessDTO): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(`/app/pro-work-process/${id}`, data as unknown as Record<string, unknown>, {
    showLoading: true,
    loadingText: '保存中...',
  })
}

// ==================== 状态机操作 (V3.3) ====================

/**
 * 开始工序：READY → IN_PROGRESS。
 */
export function startWorkProcessApi(id: number): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(`/app/pro-work-process/${id}/start`, {}, {
    showLoading: true,
    loadingText: '开始中...',
  })
}

/**
 * 报工并送检：IN_PROGRESS → WAIT_INSPECTION。
 */
export function reportWorkProcessApi(id: number, reportQty: number, qcResultNote?: string): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(`/app/pro-work-process/${id}/report`, null, {
    params: { reportQty, qcResultNote },
    showLoading: true,
    loadingText: '报工中...',
  })
}

/**
 * 报工完成（无需质检）：IN_PROGRESS → COMPLETED。
 */
export function reportCompleteWorkProcessApi(id: number, reportQty: number): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(`/app/pro-work-process/${id}/report-complete`, null, {
    params: { reportQty },
    showLoading: true,
    loadingText: '报工中...',
  })
}

/**
 * 开始返工：REJECTED → REWORK。
 */
export function reworkStartWorkProcessApi(id: number): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(`/app/pro-work-process/${id}/rework-start`, {}, {
    showLoading: true,
    loadingText: '发起返工...',
  })
}

/**
 * 返工完成：REWORK → WAIT_INSPECTION。
 */
export function reworkCompleteWorkProcessApi(id: number, reportQty: number): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(`/app/pro-work-process/${id}/rework-complete`, null, {
    params: { reportQty },
    showLoading: true,
    loadingText: '返工完成...',
  })
}
