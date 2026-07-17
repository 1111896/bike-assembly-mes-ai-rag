import http from '@/utils/request'
import type { WorkOrderVO } from '@/types/workOrder'

/**
 * 生产工单 API — 调用 /app/** 端点。
 */

/**
 * 获取全部工单列表（非分页，返回纯数组）。
 * GET /app/pro-work-order/list
 */
export function getWorkOrderListApi(): Promise<WorkOrderVO[]> {
    //http.get：封装好的 axios 发起 GET 请求
  return http.get<WorkOrderVO[]>('/app/pro-work-order/list', { showLoading: false })
}

/**
 * 获取工单详情。
 * GET /app/pro-work-order/{id}
 */
export function getWorkOrderDetailApi(id: number): Promise<WorkOrderVO> {
  return http.get<WorkOrderVO>(`/app/pro-work-order/${id}`, { showLoading: false })
}
