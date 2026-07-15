import request from './request'

interface JimuReportUrlVO {
  url: string
  token: string
  expiresIn: number
}

/** 获取报表设计器 URL */
export function getJimuDesignerUrl(): Promise<JimuReportUrlVO> {
  return request.get('/admin/report/jimu/designer-url')
}

/** 获取报表预览 URL */
export function getJimuViewUrl(): Promise<JimuReportUrlVO> {
  return request.get('/admin/report/jimu/view-url')
}
