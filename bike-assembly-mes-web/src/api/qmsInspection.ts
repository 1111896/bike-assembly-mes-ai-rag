import request from './request'
import type { PageResult, QmsInspection } from '@/types/api'

const BASE = '/admin/qms-inspection'

export function getQmsInspectionList(params?: Record<string, unknown>) {
  return request.get<PageResult<QmsInspection>>(`${BASE}/list`, { params })
}

export function getQmsInspectionById(id: number) {
  return request.get(`${BASE}/${id}`)
}

export function createQmsInspection(data: QmsInspection) {
  return request.post(BASE, data)
}

export function updateQmsInspection(id: number, data: QmsInspection) {
  return request.put(`${BASE}/${id}`, data)
}

export function deleteQmsInspection(id: number) {
  return request.delete(`${BASE}/${id}`)
}
