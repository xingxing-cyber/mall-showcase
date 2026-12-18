import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'

const request = axios.create({
  baseURL: '/api',
  timeout: 20000
})

// -------- 请求拦截：自动带 token --------
request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('mall_token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// -------- 响应拦截：统一处理 code --------
request.interceptors.response.use(
  (response) => {
    const res = response.data

    // 后端约定 code=0 成功
    if (res.code === 0) {
      return res.data
    }

    // 未登录/过期
    if (res.code === 1002 || res.code === 2005) {
      window.dispatchEvent(new Event('mall:expired'))
      ElMessage.warning(res.msg || '请先登录')
      router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
      return Promise.reject(new Error(res.msg))
    }

    ElMessage.error(res.msg || '操作失败')
    return Promise.reject(new Error(res.msg || 'error'))
  },
  (error) => {
    // HTTP 层错误（401/403 等）
    const status = error.response?.status
    if (status === 401) {
      window.dispatchEvent(new Event('mall:expired'))
      ElMessage.warning('登录已过期，请重新登录')
      router.push({ name: 'login', query: { redirect: router.currentRoute.value.fullPath } })
    } else if (status === 403) {
      ElMessage.error('无权限访问')
    } else if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请检查网络')
    } else {
      ElMessage.error(error.response?.data?.msg || '网络异常')
    }
    return Promise.reject(error)
  }
)

export default request
