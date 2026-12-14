import request from './request'

export type ShortcutKey = 'workOrder' | 'workProcess' | 'inspection' | 'andon' | 'repair' | 'inventory'

export interface HomePreference {
  shortcutKeys: ShortcutKey[]
}

export function getHomePreference() {
  return request.get<HomePreference>('/admin/user/home-preference')
}

export function saveHomePreference(shortcutKeys: ShortcutKey[]) {
  return request.put<HomePreference>('/admin/user/home-preference', { shortcutKeys })
}
