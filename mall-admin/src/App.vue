<template>
  <main v-if="!auth.token && !auth.demo" class="login">
    <div class="login-card">
      <div class="cover">
        <div class="brand"><img :src="auth.store.logo || `${base}brand.svg`" alt=""><span>{{ auth.store.name }}</span></div>
        <img class="illustration" :src="`${base}operations.svg`" alt="">
      </div>
      <form @submit.prevent="login">
        <h1>登录运营后台</h1>
        <p>请使用管理员账号登录{{ auth.store.name }}</p>
        <label for="username">管理员账号</label>
        <el-input id="username" v-model.trim="form.username" :prefix-icon="User" placeholder="输入管理员账号" autocomplete="username" size="large" />
        <label for="password">密码</label>
        <el-input id="password" v-model="form.password" :prefix-icon="Lock" type="password" show-password placeholder="输入登录密码" autocomplete="current-password" size="large" />
        <el-button native-type="submit" type="primary" size="large" :loading="loading" :disabled="!form.username || !form.password">登录 <el-icon><Right /></el-icon></el-button>
      </form>
    </div>
  </main>
  <main v-else-if="!auth.user" class="login">
    <div>访问过于频繁，请稍后刷新页面重试。<el-button text @click="auth.reset()">退出登录</el-button></div>
  </main>
  <AdminShell v-else-if="auth.user && allowed(auth.role,route.path)" @logout="auth.reset()" />
</template>

<script setup>
import { ref } from 'vue'
import { Lock, Right, User } from '@element-plus/icons-vue'
import { useRouter, useRoute } from 'vue-router'
import { allowed } from './roles'
import { api, useAuth } from './api'
import AdminShell from './AdminShell.vue'

const base = import.meta.env.BASE_URL
const auth = useAuth(), form = ref({ username:'admin', password:'' })
const router = useRouter(), route = useRoute()
api.get('/store',{silent:true}).then(data=>auth.setStore(data)).catch(()=>{})
const loading = ref(false)
async function login() {
  loading.value = true
  try {
    await auth.login(form.value)
    if (auth.user && !allowed(auth.role,route.path)) await router.replace(auth.home)
  } catch { /* request interceptor */ }
  finally { loading.value = false; form.value.password = '' }
}
</script>

<style scoped>
.login { min-height: 100vh; min-height: 100dvh; display: grid; place-items: center; padding: 24px; background: radial-gradient(at 50% 95%, #e8eeff, transparent 65%), #f6f8fc; }
.login-card { width: min(976px,100%); display: grid; grid-template-columns: 1.04fr 1fr; min-height: 544px; border-radius: 28px; overflow: hidden; background: white; box-shadow: 0 24px 90px #18377314; }
.cover { background: linear-gradient(145deg,#ecf4ff,#b5d1ff); padding: 42px; position: relative; isolation: isolate; }
.cover::before { content: ''; position: absolute; inset: 0; z-index: -1; background-image: linear-gradient(#ffffff52 1px,transparent 1px),linear-gradient(90deg,#ffffff52 1px,transparent 1px); background-size: 44px 44px; mask-image: linear-gradient(155deg,transparent 10%,black 95%); }
.illustration { position: absolute; width: 94%; left: 3%; top: 55%; transform: translateY(-50%); }
.login form { display: flex; flex-direction: column; justify-content: center; min-width: 0; padding: 52px clamp(28px, 5vw, 68px); }
.login h1 { font-size: 30px; }
.login p { color: var(--muted); margin: 10px 0 12px; }
.login label { font-weight: 550; margin: 24px 0 9px; }
.login :deep(.el-input__wrapper) { min-height: 46px; }
.login .el-button { margin-top: 32px; height: 48px; font-weight: 600; font-size: 16px; }
.login .el-button .el-icon { margin-left: 10px; }
.brand { display:flex; align-items:center; gap:10px; font-size:21px; font-weight:750; letter-spacing:-.7px }
.brand span { overflow:hidden; text-overflow:ellipsis; white-space:nowrap; max-width:clamp(110px,26vw,320px) }
.brand img { flex:none; width:36px; height:36px; object-fit:contain }
@media (max-width: 740px) {
  .login { padding: 16px; }
  .login-card { grid-template-columns: minmax(0,1fr); min-height: auto; max-width: 430px; border-radius: 22px; }
  .login form { padding: 32px 24px; }
  .login h1 { font-size: 24px; }
  .brand span { max-width:calc(100% - 150px) }
  .cover { padding: 32px 22px; overflow: hidden; }
  .illustration { width: 119px; right: 3%; left: auto; top: 50%; }
}
</style>
