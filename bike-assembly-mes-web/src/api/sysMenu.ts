import request from './request'
import type { SysMenu, PageResult } from '@/types/api'

const BASE = '/admin/sys-menu'

export function getSysMenuList(params?: Record<string, unknown>) {
  return request.get<PageResult<SysMenu>>(`${BASE}/list`, { params })  // V2.3 分页
}

export function getSysMenuById(id: number) {
  return request.get(`${BASE}/${id}`)
}

export function createSysMenu(data: SysMenu) {
  return request.post(BASE, data)
}

export function updateSysMenu(id: number, data: SysMenu) {
  return request.put(`${BASE}/${id}`, data)
}

export function deleteSysMenu(id: number) {
  return request.delete(`${BASE}/${id}`)
}
