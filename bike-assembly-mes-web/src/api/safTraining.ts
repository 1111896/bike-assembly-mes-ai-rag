import request from './request'
import type { SafTraining } from '@/types/api'

const BASE = '/admin/saf-training'

export function getSafTrainingList(params?: Record<string, unknown>) {
  return request.get(`${BASE}/list`, { params })
}

export function getSafTrainingById(id: number) {
  return request.get(`${BASE}/${id}`)
}

export function createSafTraining(data: SafTraining) {
  return request.post(BASE, data)
}

export function updateSafTraining(id: number, data: SafTraining) {
  return request.put(`${BASE}/${id}`, data)
}

export function deleteSafTraining(id: number) {
  return request.delete(`${BASE}/${id}`)
}
