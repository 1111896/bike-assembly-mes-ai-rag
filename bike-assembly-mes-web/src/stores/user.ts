import { defineStore } from 'pinia'
import { ref, computed } from 'vue'

export interface UserInfo {
  id: number
  username: string
  nickname: string
  roleId: number
  token: string
  permissions: string[]
  dataScope: string
}

export const useUserStore = defineStore('user', () => {
  const userInfo = ref<UserInfo | null>(loadUserInfo())

  const token = computed(() => userInfo.value?.token || '')
  const nickname = computed(() => userInfo.value?.nickname || '未登录')
  const username = computed(() => userInfo.value?.username || '')
  const isLoggedIn = computed(() => !!userInfo.value?.token)
  const permissions = computed(() => userInfo.value?.permissions || [])
  const dataScope = computed(() => userInfo.value?.dataScope || 'SELF')

  function loadUserInfo(): UserInfo | null {
    try {
      const raw = localStorage.getItem('userInfo')
      return raw ? JSON.parse(raw) : null
    } catch {
      return null
    }
  }

  function login(info: UserInfo) {
    userInfo.value = info
    localStorage.setItem('token', info.token)
    localStorage.setItem('userInfo', JSON.stringify(info))
  }

  function logout() {
    userInfo.value = null
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
  }

  return { userInfo, token, nickname, username, isLoggedIn, permissions, dataScope, login, logout }
})
