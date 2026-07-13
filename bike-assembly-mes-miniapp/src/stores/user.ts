import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { STORAGE_KEYS } from '@/constants'
import type { UserInfo } from '@/types/api'

/**
 * 用户状态 Store。
 *
 * 维护 token、当前用户基本信息、登录状态。
 * 支持从本地存储恢复登录状态，以及登录/退出操作。
 * 不将明文密码保存到本地。
 */
export const useUserStore = defineStore('user', () => {
  const userInfo = ref<UserInfo | null>(loadUserInfo())

  const token = computed(() => userInfo.value?.token || '')
  const nickname = computed(() => userInfo.value?.nickname || '未登录')
  const username = computed(() => userInfo.value?.username || '')
  const isLoggedIn = computed(() => !!userInfo.value?.token)

  /**
   * 从本地存储恢复登录状态。
   */
  function loadUserInfo(): UserInfo | null {
    try {
      const raw = uni.getStorageSync(STORAGE_KEYS.USER_INFO)
      if (raw) {
        const parsed: unknown = JSON.parse(raw)
        const info = parsed as UserInfo
        // 有效性校验
        if (info && info.token && info.id) {
          return info
        }
      }
      return null
    } catch {
      return null
    }
  }

  /**
   * 登录成功后保存状态到 Store 和本地存储。
   */
  function login(info: UserInfo): void {
    userInfo.value = info
    try {
      uni.setStorageSync(STORAGE_KEYS.TOKEN, info.token)
      uni.setStorageSync(STORAGE_KEYS.USER_INFO, JSON.stringify(info))
    } catch {
      // 存储写入失败不影响内存状态
    }
  }

  /**
   * 退出登录：清空 Store 和本地存储。
   */
  function logout(): void {
    userInfo.value = null
    try {
      uni.removeStorageSync(STORAGE_KEYS.TOKEN)
      uni.removeStorageSync(STORAGE_KEYS.USER_INFO)
    } catch {
      // 存储清理失败不影响内存状态
    }
  }

  return { userInfo, token, nickname, username, isLoggedIn, login, logout }
})
