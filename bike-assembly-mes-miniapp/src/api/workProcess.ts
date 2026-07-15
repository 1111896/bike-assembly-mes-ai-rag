import http from '@/utils/request'
import type { WorkProcessVO, WorkProcessDTO } from '@/types/workProcess'

/**
 * 工序流转 API — 调用 /app/pro-work-process 端点。
 */

/**
 * 获取全部工序流转记录（非分页，返回纯数组）。
 * GET /app/pro-work-process/list
 *
 * 按工单筛选在前端完成。
 */
export function getWorkProcessListApi(): Promise<WorkProcessVO[]> {
  return http.get<WorkProcessVO[]>('/app/pro-work-process/list', { showLoading: false })
}

/**
 * 获取单条工序流转记录详情。
 * GET /app/pro-work-process/{id}
 */
export function getWorkProcessDetailApi(id: number): Promise<WorkProcessVO> {
  return http.get<WorkProcessVO>(`/app/pro-work-process/${id}`, { showLoading: false })
}

/**
 * 新建工序报工记录（开始一道工序）。
 * POST /app/pro-work-process
 *
 * 操作人由服务端自动填充，前端无需传 operator。
 */
export function createWorkProcessApi(data: WorkProcessDTO): Promise<WorkProcessVO> {
  return http.post<WorkProcessVO>('/app/pro-work-process', data as unknown as Record<string, unknown>, {
    showLoading: true,
    loadingText: '提交中...',
  })
}

/**
 * 更新工序报工记录（报工数量、质检结果等）。
 * PUT /app/pro-work-process/{id}
 */
export function updateWorkProcessApi(id: number, data: WorkProcessDTO): Promise<WorkProcessVO> {
  return http.put<WorkProcessVO>(`/app/pro-work-process/${id}`, data as unknown as Record<string, unknown>, {
    showLoading: true,
    loadingText: '保存中...',
  })
}
