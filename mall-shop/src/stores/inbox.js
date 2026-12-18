import { defineStore } from 'pinia'
import { ref } from 'vue'
import request from '@/utils/request'
import { useUserStore } from './user'

export const useInbox = defineStore('inbox', () => {
  const unread = ref(0), user = useUserStore()
  let latest = 0
  async function refresh() {
    const token = user.token, version = ++latest
    if (!token) { unread.value=0; return }
    try {
      const count = await request.get('/messages/unread')
      if (token===user.token && version===latest) unread.value = count
    } catch { /* 未读提醒失败不影响购物 */ }
  }
  return { unread, refresh }
})
