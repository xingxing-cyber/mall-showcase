import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import request from '@/utils/request'
import { login as loginApi, getUserInfo } from '@/api'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('mall_token') || '')
  const user = ref(JSON.parse(localStorage.getItem('mall_user') || 'null'))

  const isLoggedIn = computed(() => !!token.value)
  const nickname = computed(() => user.value?.nickname || user.value?.username || '未登录')

  async function login(form) {
    return accept(await loginApi(form))
  }

  async function enterDemo() {
    if (!token.value) accept(await request.post('/demo/guest'))
  }

  function accept(data) {
    token.value = data.token
    user.value = data.user
    localStorage.setItem('mall_user', JSON.stringify(data.user))
    localStorage.setItem('mall_token', data.token)
    return data
  }

  async function refreshUser() {
    if (!token.value) return
    try {
      user.value = await getUserInfo()
      localStorage.setItem('mall_user', JSON.stringify(user.value))
    } catch (error) {
      if (error.response?.status !== 429) logout()
    }
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('mall_token')
    localStorage.removeItem('mall_user')
  }

  return { token, user, isLoggedIn, nickname, login, enterDemo, refreshUser, logout }
})
