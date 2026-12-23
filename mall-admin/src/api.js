import axios from 'axios'
import { roles } from './roles'
import { defineStore } from 'pinia'
import { ElMessage, ElMessageBox } from 'element-plus'

export const useAuth = defineStore('auth', {
  state: () => ({ demo:false, token: sessionStorage.getItem('ops-token') || '', user:null, store:{name:'优选商城',logo:''} }),
  getters: { role: state => state.user?.role, home: state => roles[state.user?.role]?.home || '/' },
  actions: {
    reset() {
      if (this.demo) {
        if (localStorage.getItem('mall_token') === this.token) {
          localStorage.removeItem('mall_token')
          localStorage.removeItem('mall_user')
        }
        location.replace('/login?admin=1')
      } else sessionStorage.removeItem('ops-token')
      this.token = ''
      this.user = null
    },
    async refresh() {
      const user = await api.get('/user/info')
      if (!roles[user.role] || this.demo !== (user.role === 'DEMO')) return this.reset()
      this.user = user
    },
    async login(credentials) {
      const {user, token} = await api.post('/auth/login', credentials)
      if (!roles[user.role] || user.role === 'DEMO') return ElMessage.error('请使用管理员账号')
      sessionStorage.setItem('ops-token', token)
      this.token = token
      this.user = user
    },
    setStore(settings) {
      this.store=settings
      document.title = settings.name + ' · 运营后台'
      const icon = document.querySelector('link[rel="icon"]')
      if (icon) icon.href = settings.logo || import.meta.env.BASE_URL+'brand.svg'
    }
  }
})
export const api = axios.create({baseURL:'/api', timeout:15000})
api.interceptors.request.use(config => {
  const auth = useAuth()
  const read = config.method === 'get' && config.responseType !== 'blob'
  const tool = config.method === 'post' && config.url === '/demo/tools/test'
  if (auth.demo && !read && !tool) {
    ElMessage.warning('演示后台仅支持查看，无法修改或导出数据')
    return Promise.reject(Object.assign(new Error('演示后台只读'), {config:{silent:true}}))
  }
  if (auth.token) config.headers.Authorization = `Bearer ${auth.token}`
  return config
})
api.interceptors.response.use(async ({data,config}) => {
  if (config.responseType === 'blob') {
    if (data.type.includes('spreadsheetml.sheet')) return data
    try { data = JSON.parse(await data.text()) } catch { data = {msg:'导出失败，请重试'} }
  }
  if (data.code === 0) return data.data
  if (!config.silent) ElMessage.error(data.msg)
  return Promise.reject(new Error(data.msg))
}, err => {
  if (err.response?.status === 401) useAuth().reset()
  if (!err.config?.silent) ElMessage.error(err.response?.data?.msg || '请求失败，请检查网络')
  return Promise.reject(err)
})
export const confirm = text => ElMessageBox.confirm(text, '请确认', {type:'warning'}).then(() => true, () => false)
export const money = value => Number(value).toLocaleString('zh-CN',{style:'currency',currency:'CNY'})
