import type { FaceReadiness, FaceReadinessDiagnostics, FaceTemplateDetail } from '@/api/face'

export function facePresentation(detail: FaceTemplateDetail | null, readiness: FaceReadiness | FaceReadinessDiagnostics | null) {
  if (!detail) return { label: '检查中', type: 'info' as const, description: '正在读取人脸模板状态。' }
  if (detail.cleanupStatus === 'PENDING') return { label: '已停用 · 清理中', type: 'info' as const, description: '刷脸登录已停用，正在清理检索向量。' }
  if (detail.cleanupStatus === 'ERROR') return { label: '已停用 · 清理重试中', type: 'warning' as const, description: '刷脸登录已停用，向量清理暂未完成，系统将自动重试。' }
  if (detail.cleanupStatus === 'COMPLETED') return { label: '已撤销 · 已清理', type: 'info' as const, description: '识别特征及检索向量已清理，可重新录入。' }
  if (!detail.registered) return { label: '未录入', type: 'info' as const, description: '当前账号尚未录入人脸，可上传照片或使用摄像头采集。' }
  if (detail.indexStatus === 'ERROR') return { label: '同步失败', type: 'warning' as const, description: '模板同步失败，系统正在重试，暂不能刷脸登录。' }
  if (!detail.usable) return { label: '同步中', type: 'info' as const, description: '模板已提交，等待检索向量同步完成。' }
  if (!readiness) return { label: '登录状态待确认', type: 'warning' as const, description: '模板已同步，尚未确认系统是否允许登录。' }
  if (!readiness.ready) return { label: '登录未启用', type: 'warning' as const, description: readiness.reason || '模板已同步，刷脸登录暂未开放。' }
  if (readiness.demoMode && !('thresholdCalibrated' in readiness && readiness.thresholdCalibrated)) return { label: '演示可用 · 阈值未标定', type: 'warning' as const, description: '可用于课程刷脸演示，识别阈值未经真实样本标定。' }
  return { label: '可以刷脸登录', type: 'success' as const, description: '模板已同步，系统已开放刷脸登录。' }
}

export function faceRequestError(error: unknown, fallback = '人脸操作失败，请重试'): string {
  const value = error as { response?: { status?: number; data?: { msg?: string } }; message?: string; code?: string }
  if (value?.response?.status === 413) return '请求过大：最多 3 张照片，每张不超过 4 MB'
  if (value?.response?.data?.msg) return value.response.data.msg
  if (value?.code === 'ERR_NETWORK') return '无法连接 MES 服务，请稍后重试'
  if (value?.code === 'ECONNABORTED') return '识别请求超时，请重试或使用密码登录'
  return value?.message || fallback
}
