import http from '@/utils/request'
import type { QmsInspectionVO, QmsInspectionItemVO, CreateInspectionDTO, EnterInspectionResultDTO } from '@/types/inspection'

/**
 * 质量检验 API — 调用 /app/qms-inspection 和 /app/qms-inspection-item 端点。
 */

/**
 * 获取质检单列表（非分页，返回纯数组）。
 * GET /app/qms-inspection/list?scope=mine
 *
 * 支持按工单 ID 筛选，不传则获取全部。
 */
export function getInspectionListApi(workOrderId?: number, scope: string = 'mine'): Promise<QmsInspectionVO[]> {
  let url = `/app/qms-inspection/list?scope=${encodeURIComponent(scope)}`
  if (workOrderId) {
    url += `&workOrderId=${workOrderId}`
  }
  return http.get<QmsInspectionVO[]>(url, { showLoading: false })
}

/**
 * 获取质检单详情。
 * GET /app/qms-inspection/{id}
 */
export function getInspectionDetailApi(id: number): Promise<QmsInspectionVO> {
  return http.get<QmsInspectionVO>(`/app/qms-inspection/${id}`, { showLoading: false })
}

/**
 * 录入检验结果：更新已有待检质检单，status: 0 → 1。
 * PUT /app/qms-inspection/{id}/result
 * [幂等保护] 传递 idempotencyKey 防止重复提交
 */
export function enterInspectionResultApi(id: number, data: EnterInspectionResultDTO, idempotencyKey?: string): Promise<QmsInspectionVO> {
  return http.put<QmsInspectionVO>(
    `/app/qms-inspection/${id}/result`,
    data as unknown as Record<string, unknown>,
    {
      showLoading: true,
      loadingText: '提交中...',
      header: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    },
  )
}

/**
 * 确认质检结果：status: 1 → 2，联动工序状态机。
 * PUT /app/qms-inspection/{id}/confirm
 * [幂等保护] 传递 idempotencyKey 防止重复提交
 */
export function confirmInspectionApi(id: number, idempotencyKey?: string): Promise<QmsInspectionVO> {
  return http.put<QmsInspectionVO>(
    `/app/qms-inspection/${id}/confirm`,
    {},
    {
      showLoading: true,
      loadingText: '确认中...',
      header: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : undefined,
    },
  )
}

/**
 * 新建质检单（仅调试/管理端使用，正常流程由报工自动生成）。
 * POST /app/qms-inspection
 */
export function createInspectionApi(data: CreateInspectionDTO): Promise<QmsInspectionVO> {
  return http.post<QmsInspectionVO>(
    '/app/qms-inspection',
    data as unknown as Record<string, unknown>,
    { showLoading: true, loadingText: '提交中...' },
  )
}

/**
 * 获取质检项参考数据（非分页，可按工序筛选）。
 * GET /app/qms-inspection-item/list
 */
export function getInspectionItemListApi(processId?: number): Promise<QmsInspectionItemVO[]> {
  const url = processId
    ? `/app/qms-inspection-item/list?processId=${processId}`
    : '/app/qms-inspection-item/list'
  return http.get<QmsInspectionItemVO[]>(url, { showLoading: false })
}
