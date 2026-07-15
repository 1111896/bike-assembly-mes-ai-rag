/**
 * 质量检验类型定义
 *
 * 对应后端 com.bikeassembly.vo.QmsInspectionVO / QmsInspectionItemVO / QmsDefectVO
 */

/** 质检单 VO — 对应 QmsInspectionVO */
export interface QmsInspectionVO {
  inspectionId: number
  inspectionNo: string
  workOrderId: number
  processId: number | null
  /** P=合格, F=不合格, 0=待检 */
  result: string
  /** 质检明细 JSON 字符串 */
  detailsJson: string
  inspector: string | null
  inspectionTime: string
  /** 1=正常, 0=作废 */
  status: string
}

/** 质检项 VO — 对应 QmsInspectionItemVO */
export interface QmsInspectionItemVO {
  inspectionItemId: number
  processId: number | null
  itemName: string
  standard: string | null
  checkMethod: string | null
  status: string
  createTime: string
}

/** 质检明细单项（从 detailsJson 解析） */
export interface InspectionDetailItem {
  /** 质检项名称 */
  itemName: string
  /** 检验标准 */
  standard: string
  /** P=合格, F=不合格 */
  result: 'P' | 'F'
  /** 实际情况描述 */
  actual: string
}

/** 创建质检单请求 DTO */
export interface CreateInspectionDTO {
  workOrderId: number
  processId: number
  /** P=合格, F=不合格 */
  result: string
  /** 质检明细 JSON 字符串 */
  detailsJson: string
}

/** 获取质检结果标签 */
export function getInspectionResultLabel(result: string): string {
  switch (result) {
    case 'P':
      return '合格'
    case 'F':
      return '不合格'
    case '0':
      return '待检'
    default:
      return '未知'
  }
}

/** 获取质检结果颜色类名 */
export function getInspectionResultClass(result: string): string {
  switch (result) {
    case 'P':
      return 'qc--pass'
    case 'F':
      return 'qc--fail'
    default:
      return 'qc--pending'
  }
}

/** 获取质检状态标签 */
export function getInspectionStatusLabel(status: string): string {
  switch (status) {
    case '1':
      return '正常'
    case '0':
      return '已作废'
    default:
      return '未知'
  }
}
