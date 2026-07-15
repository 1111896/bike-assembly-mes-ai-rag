import http from '@/utils/request'
import type { EqmRepairOrderVO, EqmRepairOrderDTO } from '@/types/repair'

/**
 * 设备报修 API — 调用 /app/eqm-repair-order 端点。
 */

/**
 * 获取维修单列表（非分页，返回纯数组）。
 * GET /app/eqm-repair-order/list
 *
 * 支持按设备 ID 筛选。
 */
export function getRepairListApi(equipmentId?: number): Promise<EqmRepairOrderVO[]> {
  const url = equipmentId
    ? `/app/eqm-repair-order/list?equipmentId=${equipmentId}`
    : '/app/eqm-repair-order/list'
  return http.get<EqmRepairOrderVO[]>(url, { showLoading: false })
}

/**
 * 获取维修单详情。
 * GET /app/eqm-repair-order/{id}
 */
export function getRepairDetailApi(id: number): Promise<EqmRepairOrderVO> {
  return http.get<EqmRepairOrderVO>(`/app/eqm-repair-order/${id}`, { showLoading: false })
}

/**
 * 提交设备报修。
 * POST /app/eqm-repair-order
 *
 * 报修人由服务端自动填充。
 */
export function createRepairApi(data: EqmRepairOrderDTO): Promise<EqmRepairOrderVO> {
  return http.post<EqmRepairOrderVO>(
    '/app/eqm-repair-order',
    data as unknown as Record<string, unknown>,
    { showLoading: true, loadingText: '提交中...' },
  )
}

/**
 * 更新维修单（接单、填写结果、完成）。
 * PUT /app/eqm-repair-order/{id}
 *
 * 维修人由服务端自动填充。
 */
export function updateRepairApi(id: number, data: EqmRepairOrderDTO): Promise<EqmRepairOrderVO> {
  return http.put<EqmRepairOrderVO>(
    `/app/eqm-repair-order/${id}`,
    data as unknown as Record<string, unknown>,
    { showLoading: true, loadingText: '处理中...' },
  )
}
