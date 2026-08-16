import request from './request'

const BASE = '/admin/ai'

/** AI 质检分析：质检不合格原因与建议（未配置 Key 时返回降级提示） */
export function analyzeDefect(inspectionId: number) {
  return request.post(`${BASE}/defect-analysis`, { inspectionId })
}
