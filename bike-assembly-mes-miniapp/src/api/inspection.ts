import http from '@/utils/request'
import type { QmsInspectionVO, QmsInspectionItemVO, CreateInspectionDTO } from '@/types/inspection'

/**
 * 质量检验 API — 调用 /app/qms-inspection 和 /app/qms-inspection-item 端点。
 */

/**
 * 获取质检单列表（非分页，返回纯数组）。
 * GET /app/qms-inspection/list
 *
 * 支持按工单 ID 筛选，不传则获取全部。
 */
export function getInspectionListApi(workOrderId?: number): Promise<QmsInspectionVO[]> {
  const url = workOrderId
    ? `/app/qms-inspection/list?workOrderId=${workOrderId}`
    : '/app/qms-inspection/list'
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
 * 新建质检单。
 * POST /app/qms-inspection
 *
 * 质检单号、检验人由服务端自动填充。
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
