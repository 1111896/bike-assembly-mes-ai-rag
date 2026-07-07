import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useUserStore = defineStore('user', () => {
  const username = ref('管理员')
  const nickname = ref('系统管理员')

  function setUser(name: string, nick: string) {
    username.value = name
    nickname.value = nick
  }

  return { username, nickname, setUser }
})
