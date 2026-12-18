import axios from 'axios'
import { roles } from './roles'
import { defineStore } from 'pinia'
import { ElMessage, ElMessageBox } from 'element-plus'

export const useAuth = defineStore('auth', {
  state: () => ({ token: sessionStorage.getItem('ops-token') || '', user:null, store:{name:'优选商城',logo:''} }),
  getters: { role: state => state.user?.role, home: state => roles[state.user?.role]?.home || '/' },
  actions: {
    reset() { this.token = ''; this.user=null; sessionStorage.removeItem('ops-token') },
    async refresh() {
      const user = await api.get('/user/info')
      if (!roles[user.role]) return this.reset()
      this.user = user
    },
    async login(credentials) {
      const {user, token} = await api.post('/auth/login', credentials)
      if (!roles[user.role]) return ElMessage.error('请使用管理员账号')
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
  if (useAuth().token) config.headers.Authorization = `Bearer ${useAuth().token}`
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
