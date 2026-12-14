import request from './request'
import type { BaseWorkUnit } from '@/types/api'

export interface MesFactory {
  factoryId: number
  factoryCode: string
  factoryName: string
  latitude: number | null
  longitude: number | null
  status: string
}

const BASE = '/admin/factories'

export function listFactories() { return request.get<MesFactory[]>(BASE) }
export function createFactory(data: Omit<MesFactory, 'factoryId'>) { return request.post(BASE, data) }
export function updateFactory(id: number, data: Omit<MesFactory, 'factoryId'>) { return request.put(`${BASE}/${id}`, data) }
export function deleteFactory(id: number) { return request.delete(`${BASE}/${id}`) }
export function listFactoryUnits() { return request.get<BaseWorkUnit[]>(`${BASE}/units`) }
export function assignFactoryUnit(id: number, data: Pick<BaseWorkUnit, 'factoryId' | 'layoutX' | 'layoutY'>) {
  return request.put(`${BASE}/units/${id}`, data)
}
