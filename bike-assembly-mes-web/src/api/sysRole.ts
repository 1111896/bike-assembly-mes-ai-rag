import request from './request'
import type { SysRole, PageResult } from '@/types/api'

const BASE = '/admin/sys-role'

export function getSysRoleList(params?: Record<string, unknown>) {
  return request.get<PageResult<SysRole>>(`${BASE}/list`, { params })  // V2.3 分页
}

export function getSysRoleById(id: number) {
  return request.get(`${BASE}/${id}`)
}

export function createSysRole(data: SysRole) {
  return request.post(BASE, data)
}

export function updateSysRole(id: number, data: SysRole) {
  return request.put(`${BASE}/${id}`, data)
}

export function deleteSysRole(id: number) {
  return request.delete(`${BASE}/${id}`)
}
