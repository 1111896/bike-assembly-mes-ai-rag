import http from '@/utils/request'
import type { AndonAlertVO, AndonAlertDTO } from '@/types/andon'

/**
 * 安灯告警 API — 调用 /app/andon-alert 端点。
 */

/**
 * 获取安灯告警列表（非分页，返回纯数组）。
 * GET /app/andon-alert/list
 *
 * scope: mine=我提交的, pending=待我处理, all=全部
 * relation: submitted=我提交的, assigned=待我处理
 */
export function getAndonListApi(params?: { scope?: string; relation?: string; workOrderId?: number }): Promise<AndonAlertVO[]> {
  const query = new URLSearchParams()
  if (params?.scope) query.set('scope', params.scope)
  if (params?.relation) query.set('relation', params.relation)
  if (params?.workOrderId) query.set('workOrderId', String(params.workOrderId))
  const qs = query.toString()
  return http.get<AndonAlertVO[]>(`/app/andon-alert/list${qs ? '?' + qs : ''}`, { showLoading: false })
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
 * 受理安灯告警。
 * PUT /app/andon-alert/{id}/accept
 *
 * 处理人由服务端自动填充。
 */
export function acceptAndonApi(id: number): Promise<AndonAlertVO> {
  return http.put<AndonAlertVO>(
    `/app/andon-alert/${id}/accept`,
    {},
    { showLoading: true, loadingText: '受理中...' },
  )
}

/**
 * 关闭安灯告警。
 * PUT /app/andon-alert/{id}/close
 */
export function closeAndonApi(id: number): Promise<AndonAlertVO> {
  return http.put<AndonAlertVO>(
    `/app/andon-alert/${id}/close`,
    {},
    { showLoading: true, loadingText: '关闭中...' },
  )
}
