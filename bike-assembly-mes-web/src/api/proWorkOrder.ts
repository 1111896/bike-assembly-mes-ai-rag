import request from './request'
import type { PageResult, ProWorkOrder } from '@/types/api'

const BASE = '/admin/pro-work-order'

export function getProWorkOrderList(params?: Record<string, unknown>) {
  return request.get<PageResult<ProWorkOrder>>(`${BASE}/list`, { params })
}

export function getProWorkOrderById(id: number) {
  return request.get(`${BASE}/${id}`)
}

export function createProWorkOrder(data: ProWorkOrder) {
  return request.post(BASE, data)
}

export function updateProWorkOrder(id: number, data: ProWorkOrder) {
  return request.put(`${BASE}/${id}`, data)
}

export function deleteProWorkOrder(id: number) {
  return request.delete(`${BASE}/${id}`)
}
