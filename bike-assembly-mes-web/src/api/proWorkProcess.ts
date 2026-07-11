import request from './request'
import type { PageResult, ProWorkProcess } from '@/types/api'

const BASE = '/admin/pro-work-process'

export function getProWorkProcessList(params?: Record<string, unknown>) {
  return request.get<PageResult<ProWorkProcess>>(`${BASE}/list`, { params })
}

export function getProWorkProcessById(id: number) {
  return request.get(`${BASE}/${id}`)
}

export function createProWorkProcess(data: ProWorkProcess) {
  return request.post(BASE, data)
}

export function updateProWorkProcess(id: number, data: ProWorkProcess) {
  return request.put(`${BASE}/${id}`, data)
}

export function deleteProWorkProcess(id: number) {
  return request.delete(`${BASE}/${id}`)
}
