import { useUserStore } from '@/stores/user'

export function hasPermission(perm: string): boolean {
  const userStore = useUserStore()
  return userStore.userInfo?.permissions?.includes(perm) ?? false
}

export function hasAnyPermission(...perms: string[]): boolean {
  return perms.some(p => hasPermission(p))
}
