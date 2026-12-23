<template>
  <main class="login-page">
    <div class="login-wrap">
      <aside>
        <router-link to="/" class="brand"><img :src="brand.logo" alt=""><span>{{ brand.name }}</span></router-link>
        <div class="art"><img src="/demo/earphone.svg" alt=""></div>
      </aside>
      <section class="login-card">
        <router-link class="back" to="/"><el-icon><ArrowLeft /></el-icon>返回商城</router-link>
        <template v-if="demo">
          <h1>{{ route.query.admin === '1' ? '体验管理后台' : '体验商城' }}</h1>
          <p>无需注册。演示账号有效 1 小时，每天最多与真实 AI 对话 20 轮；商城和只读后台共用示例身份。不会产生真实交易，请勿填写个人信息。</p>
          <el-button type="primary" size="large" style="width:100%" :loading="loading" @click="enterDemo">一键体验</el-button>
        </template>
        <h1 v-else>{{ tab === 'login' ? '欢迎回来' : '创建新账号' }}</h1>
        <p v-if="!demo">{{ tab === 'login' ? '登录后可查看购物车、订单和客服消息' : '注册后将自动登录'+brand.name }}</p>
        <el-tabs v-if="!demo" v-model="tab" stretch>
          <!-- 登录 -->
          <el-tab-pane label="登录" name="login">
            <el-form ref="loginRef" :model="loginForm" :rules="loginRules" label-position="top">
              <el-form-item label="用户名" prop="username">
                <el-input v-model="loginForm.username" placeholder="用户名" size="large" />
              </el-form-item>
              <el-form-item label="密码" prop="password">
                <el-input
                  v-model="loginForm.password"
                  type="password"
                  placeholder="密码"
                  size="large"
                  show-password
                  @keyup.enter="doLogin"
                />
              </el-form-item>
              <el-button
                type="primary"
                size="large"
                style="width: 100%"
                :loading="loading"
                @click="doLogin"
              >
                登录
              </el-button>
            </el-form>
          </el-tab-pane>

          <!-- 注册 -->
          <el-tab-pane label="注册" name="register">
            <el-form ref="regRef" :model="regForm" :rules="regRules" label-position="top">
              <el-form-item label="用户名" prop="username">
                <el-input v-model="regForm.username" placeholder="用户名（3-20 位字母数字下划线）" size="large" />
              </el-form-item>
              <el-form-item label="密码" prop="password">
                <el-input
                  v-model="regForm.password"
                  type="password"
                  placeholder="密码（6-32 位）"
                  size="large"
                  show-password
                />
              </el-form-item>
              <el-form-item label="昵称" prop="nickname">
                <el-input v-model="regForm.nickname" placeholder="昵称（选填）" size="large" />
              </el-form-item>
              <el-button
                type="primary"
                size="large"
                style="width: 100%"
                :loading="loading"
                @click="doRegister"
              >
                注册并登录
              </el-button>
            </el-form>
          </el-tab-pane>
        </el-tabs>

      </section>
    </div>
  </main>
</template>

<script setup>
import { demo } from '@/demo'
import { brand } from '@/brand'
import { ArrowLeft } from '@element-plus/icons-vue'
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'
import { register as registerApi } from '@/api'

const router = useRouter()
const route = useRoute()
const user = useUserStore()
const cart = useCartStore()

const tab = ref('login')
const loading = ref(false)
const loginRef = ref()
const regRef = ref()

const loginForm = reactive({ username: '', password: '' })
const regForm = reactive({ username: '', password: '', nickname: '' })

const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const regRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '长度 3-20 位', trigger: 'blur' },
    { pattern: /^[a-zA-Z0-9_]+$/, message: '只能字母数字下划线', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '长度 6-32 位', trigger: 'blur' }
  ]
}

async function enterDemo() {
  if (loading.value) return
  loading.value = true
  try {
    await user.enterDemo()
    if (route.query.admin === '1') location.replace('/admin/')
    else await afterLogin()
  } catch { /* 请求拦截器已提示 */ }
  finally { loading.value = false }
}

async function afterLogin() {
  try {
    await cart.load()
  } catch {
    /* ignore */
  }
  const redirect = route.query.redirect
  router.replace(redirect || '/')
}

async function doLogin() {
  await loginRef.value.validate()
  loading.value = true
  try {
    await user.login(loginForm)
    ElMessage.success('登录成功')
    await afterLogin()
  } catch {
    /* 错误已由拦截器提示 */
  } finally {
    loading.value = false
  }
}

async function doRegister() {
  await regRef.value.validate()
  loading.value = true
  try {
    await registerApi(regForm)
    ElMessage.success('注册成功')
    // 注册后自动登录
    await user.login({ username: regForm.username, password: regForm.password })
    await afterLogin()
  } catch {
    /* ignore */
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page { min-height: 100vh; min-height: 100dvh; padding: 32px var(--gutter); background: var(--soft); display: grid; place-items: center; }
.login-wrap { display: grid; grid-template-columns: 1fr 1fr; width: min(100%, 960px); background: white; border-radius: 28px; box-shadow: 0 18px 80px #1c346310; overflow: hidden; }
aside { position: relative; background: linear-gradient(145deg,#eff6ff,#bad3ff); padding: 38px; }
.art { position: absolute; inset: 13% 5% 4%; display: grid; place-items: center; }
.art img { width: 92%; filter: drop-shadow(12px 25px 16px #4b65982e); }
.login-card { padding: 48px clamp(32px, 5vw, 64px) 56px; min-width: 0; }
.back { display: inline-flex; align-items: center; gap: 4px; font-size: 14px; color: var(--muted); }
.back:hover { color: var(--accent); }
h1 { margin: 32px 0 5px; font-size: 30px; }
p { font-size: 14px; color: var(--muted); margin-bottom: 20px; }
.el-form { padding-top: 8px; }
.el-form-item { margin-bottom: 22px; }
.el-button { margin-top: 6px; }
@media (max-width: 760px) {
  .login-wrap { max-width: 430px; grid-template-columns: minmax(0, 1fr); }
  aside { padding: 26px 24px; }
  .art { inset: 0 10px 0 auto; width: 94px; transform: rotate(-12deg); }
  .login-card { padding: 24px 24px 32px; }
  h1 { font-size: 25px; margin-top: 14px; }
  p { font-size: 13px; margin-bottom: 10px; }
}
</style>
