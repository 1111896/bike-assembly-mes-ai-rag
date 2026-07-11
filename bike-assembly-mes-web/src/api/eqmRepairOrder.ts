import request from './request'
import type { PageResult, EqmRepairOrder } from '@/types/api'

const BASE = '/admin/eqm-repair-order'

export function getEqmRepairOrderList(params?: Record<string, unknown>) {
  return request.get<PageResult<EqmRepairOrder>>(`${BASE}/list`, { params })
}

export function getEqmRepairOrderById(id: number) {
  return request.get(`${BASE}/${id}`)
}

export function createEqmRepairOrder(data: EqmRepairOrder) {
  return request.post(BASE, data)
}

export function updateEqmRepairOrder(id: number, data: EqmRepairOrder) {
  return request.put(`${BASE}/${id}`, data)
}

export function deleteEqmRepairOrder(id: number) {
  return request.delete(`${BASE}/${id}`)
}
