import http from '@/utils/request'
import type { AndonAlertVO, AndonAlertDTO } from '@/types/andon'

/**
 * 安灯告警 API — 调用 /app/andon-alert 端点。
 */

/**
 * 获取安灯告警列表（非分页，返回纯数组）。
 * GET /app/andon-alert/list
 *
 * 支持按工单 ID 筛选。
 */
export function getAndonListApi(workOrderId?: number): Promise<AndonAlertVO[]> {
  const url = workOrderId
    ? `/app/andon-alert/list?workOrderId=${workOrderId}`
    : '/app/andon-alert/list'
  return http.get<AndonAlertVO[]>(url, { showLoading: false })
}

/**
 * 获取安灯告警详情。
 * GET /app/andon-alert/{id}
 */
export function getAndonDetailApi(id: number): Promise<AndonAlertVO> {
  return http.get<AndonAlertVO>(`/app/andon-alert/${id}`, { showLoading: false })
}

/**
 * 上报安灯告警。
 * POST /app/andon-alert
 *
 * 告警编号由服务端自动生成。
 */
export function createAndonApi(data: AndonAlertDTO): Promise<AndonAlertVO> {
  return http.post<AndonAlertVO>(
    '/app/andon-alert',
    data as unknown as Record<string, unknown>,
    { showLoading: true, loadingText: '上报中...' },
  )
}

/**
 * 更新安灯告警（处理/关闭）。
 * PUT /app/andon-alert/{id}
 */
export function updateAndonApi(id: number, data: AndonAlertDTO): Promise<AndonAlertVO> {
  return http.put<AndonAlertVO>(
    `/app/andon-alert/${id}`,
    data as unknown as Record<string, unknown>,
    { showLoading: true, loadingText: '处理中...' },
  )
}
