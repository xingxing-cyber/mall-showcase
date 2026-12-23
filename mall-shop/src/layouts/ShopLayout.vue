<template>
  <div class="shop-layout">
    <div v-if="demo" class="demo-strip">
      <span>演示环境 · 不产生真实交易</span>
      <a href="/admin/" @click.prevent="enterDemo(true)">体验管理后台 →</a>
    </div>
    <header class="shop-header">
      <div class="header-inner frame">
        <router-link to="/" class="brand"><img :src="brand.logo" alt=""><span>{{ brand.name }}</span></router-link>
        <nav class="pages" aria-label="主导航">
          <router-link to="/">首页</router-link>
          <router-link to="/products">全部商品</router-link>
          <router-link to="/flash-sales">限时秒杀</router-link>
          <router-link to="/coupons">{{ demo ? '我的券' : '领券中心' }}</router-link>
        </nav>
        <router-link class="mobile-flash" to="/flash-sales">限时秒杀</router-link>
        <form role="search" class="search" @submit.prevent="doSearch">
          <button type="submit" aria-label="搜索"><el-icon :size="20"><Search /></el-icon></button>
          <input v-model="keyword" type="search" placeholder="搜索你感兴趣的商品" aria-label="搜索商品" />
          <button type="submit" class="enter" aria-label="提交搜索"><svg width="15" height="15" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round"><path d="M13 3v7H3m4-4-4 4 4 4"/></svg></button>
        </form>
        <nav class="actions" aria-label="个人中心">
          <router-link to="/orders" aria-label="我的订单">
            <el-icon><Tickets /></el-icon><span>我的订单</span>
          </router-link>
          <router-link to="/cart" aria-label="购物车">
            <el-badge :value="cart.totalCount" :hidden="!cart.totalCount" :max="99">
              <el-icon><ShoppingCart /></el-icon>
            </el-badge><span>购物车</span>
          </router-link>
          <router-link v-if="user.isLoggedIn" to="/messages" :aria-label="`消息中心，${inbox.unread} 条未读`" title="消息中心">
            <el-badge :value="inbox.unread" :hidden="!inbox.unread" :max="99"><el-icon><Bell /></el-icon></el-badge>
          </router-link>
          <CustomerChat :key="user.user?.id" />
          <el-dropdown v-if="user.isLoggedIn" trigger="click" @command="onCommand">
            <button class="account" :aria-label="user.nickname"><el-avatar v-if="user.user?.avatar" :size="23" :src="user.user.avatar" /><el-icon v-else><User /></el-icon><b>{{ user.nickname }}</b><el-icon :size="13"><ArrowDown /></el-icon></button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="messages">消息中心{{ inbox.unread ? ` (${inbox.unread})` : '' }}</el-dropdown-item>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="benefits">会员与积分</el-dropdown-item>
                <el-dropdown-item command="coupons">{{ demo ? '我的券' : '领券中心 / 我的券' }}</el-dropdown-item>
                <el-dropdown-item command="favorites">我的收藏</el-dropdown-item>
                <el-dropdown-item command="history">浏览足迹</el-dropdown-item>
                <el-dropdown-item command="addresses">收货地址</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
          <button v-else-if="demo" class="login" :disabled="entering" @click="enterDemo(false)">{{ entering ? '进入中…' : '一键体验' }}</button>
          <router-link v-else class="login" to="/login">登录 / 注册</router-link>
        </nav>
      </div>
    </header>
    <main><router-view :key="route.path" /></main>
    <footer><div class="frame"><span>© {{ brand.name }}</span><router-link to="/products">全部商品</router-link><router-link to="/orders">我的订单</router-link></div></footer>
  </div>
</template>

<script setup>
import { demo } from '@/demo'
import { brand } from '@/brand'
import CustomerChat from '@/components/CustomerChat.vue'
import { ref, onMounted, onUnmounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { Search, ShoppingCart, Tickets, ArrowDown, User, Bell } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { useInbox } from '@/stores/inbox'
import { useCartStore } from '@/stores/cart'

const router = useRouter()
const route = useRoute()
const user = useUserStore()
const cart = useCartStore()
const inbox = useInbox()
watch(() => user.token, () => inbox.refresh(), {immediate:true})
function refreshBadge() {
  if (!document.hidden && user.isLoggedIn) inbox.refresh()
}
const timer = setInterval(refreshBadge,60000)
window.addEventListener('focus',refreshBadge)
onUnmounted(() => {
  clearInterval(timer)
  window.removeEventListener('focus',refreshBadge)
})
const keyword = ref('')
watch(() => route.query.keyword, value => { keyword.value = String(value || '') }, { immediate: true })

const entering = ref(false)
async function enterDemo(admin) {
  if (entering.value) return
  entering.value = true
  try {
    await user.enterDemo()
    if (admin) location.assign('/admin/')
    else await cart.load()
  } catch { /* 请求拦截器提示错误 */ }
  finally { entering.value = false }
}

function doSearch() {
  router.push({ name: 'products', query: { keyword: keyword.value.trim() || undefined } })
}
function onCommand(cmd) {
  if (['messages','benefits','coupons'].includes(cmd)) return router.push('/'+cmd)
  if (cmd === 'logout') {
    user.logout()
    cart.clear()
    router.push('/')
  } else router.push({ name:'account', query:{ tab:cmd } })
}
onMounted(async () => {
  if (user.isLoggedIn) {
    await user.refreshUser()
    if (!user.isLoggedIn) return
    try { await cart.load() } catch { /* 未登录或失败时忽略 */ }
  }
})
</script>

<style scoped>
.demo-strip { background:var(--tint);color:#244cc6;display:flex;justify-content:center;flex-wrap:wrap;gap:4px 18px;padding:9px;font-size:13px }
.demo-strip a { font-weight:650 }
.shop-layout { min-height: 100vh; display: flex; flex-direction: column; }
main { flex: 1; }
.shop-header { position: sticky; top: 0; background: #fff; z-index: 100; border-bottom: 1px solid var(--line); }
.header-inner, nav, nav a, .search, .search button, .account, footer .frame { display: flex; align-items: center; }
.header-inner { height: 80px; gap: clamp(24px, 3.4vw, 56px); }
nav { white-space: nowrap; font-size: 15px; gap: clamp(20px, 2vw, 36px); }
.pages, .pages a { height: 100%; }
.pages a { position: relative; font-weight: 500; }
nav a:hover, nav .router-link-exact-active, footer a:hover { color: var(--accent); }
.pages .router-link-exact-active { font-weight: 650; }
.pages .router-link-exact-active::after { content: ''; position: absolute; height: 3px; border-radius: 2px; background: currentColor; inset: auto 0 0; }
.search { background: var(--soft); border-radius: 24px; height: 42px; padding: 0 12px 0 16px; flex: 1; min-width: 100px; max-width: 420px; color: var(--muted); margin-inline: auto; }
.search:focus-within { box-shadow: 0 0 0 2px var(--accent); background: white; }
.search input { flex: 1; min-width: 0; border: none; outline: none; background: transparent; color: var(--ink); font-size: 14px; margin: 0 9px; }
.search input::placeholder { color: #858da0; }
.search .enter { border: 1px solid #dce1ea; width: 25px; height: 22px; border-radius: 6px; justify-content: center; }
nav a, .account { gap: 6px; }
.actions { font-size: 14px; gap: clamp(16px, 1.7vw, 28px); }
.actions a > .el-icon, .el-badge .el-icon { font-size: 21px; }
.el-badge { display: flex; }
.account, .login { background: var(--accent); color: white; padding: 9px 19px; border-radius: 24px; transition: background .18s; }
.login:hover, .account:hover { color: white; background: #1640d5; }
.account b { max-width: 88px; overflow: hidden; text-overflow: ellipsis; font-weight: 500; }
footer { border-top: 1px solid var(--line); color: var(--muted); font-size: 13px; }
footer .frame { gap: 24px; min-height: 78px; padding-right: 130px; }
footer span { margin-right: auto; }
.mobile-flash { display:none; color:var(--accent); font-weight:600; font-size:14px; white-space:nowrap; }
@media (max-width: 1180px) {
  footer .frame { padding-right: 0; }
  .actions a > span, .search .enter { display: none; }
  .header-inner { gap: 22px; }
}
@media (max-width: 960px) {
  .mobile-flash { display:inline-flex }
  .pages { display: none; }
  .header-inner { height: 68px; }
}
@media (max-width: 650px) {
  .header-inner { flex-wrap: wrap; height: auto; padding: 12px 0; gap: 12px; justify-content: space-between; }
  .mobile-flash { order:4 }
  .search { order: 3; height: 36px; flex-basis: calc(100% - 84px); max-width: none; }
  .actions { gap: 15px; }
  .login, .account { padding: 7px 12px; font-size: 13px; }
  .account b { max-width: 48px; }
  footer .frame { padding-right: 0; gap: 12px; font-size: 12px; }
}
@media (max-width: 470px) {
  .account b { display: none; }
  .actions { gap: 12px; }
}
@media (max-width: 365px) {
  .brand { font-size: 16px; gap: 4px; }
  .brand img { width: 25px; height: 25px; }
  .login { padding: 6px 8px; font-size: 12px; }
  .actions { gap: 8px; }
  .account { padding:6px; gap:2px }
}
</style>
