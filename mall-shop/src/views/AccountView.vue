<template>
  <div class="page-container account-page">
    <h1 class="page-title">个人中心</h1>
    <div class="identity">
      <el-avatar :size="64" :src="user.user?.avatar || undefined">{{ user.nickname.slice(0,1) }}</el-avatar>
      <div><h2>{{ user.nickname }}</h2><span v-if="demo">临时账号 · 1 小时有效</span><span v-else>账号：{{ user.user?.username }}</span></div>
      <el-button v-if="!demo" plain type="primary" @click="openProfile">编辑资料</el-button>
      <el-button v-if="!demo" text @click="password = { currentPassword:'',newPassword:'',repeat:'' }">修改密码</el-button>
    </div>
    <nav aria-label="个人中心栏目">
      <router-link v-for="(label,key) in tabs" :key="key" :to="{ name:'account', query:{ tab:key } }" :class="{ selected:key===tab }">{{ label }}</router-link>
      <router-link to="/benefits">会员与积分</router-link>
      <router-link to="/coupons">{{ demo ? '我的券' : '领券中心' }}</router-link>
    </nav>
    <el-card v-if="tab==='profile'" shadow="never">
      <template #header><div class="heading">我的订单 <router-link to="/orders">全部订单 →</router-link></div></template>
      <div class="summary">
        <router-link v-for="(label,status) in states" :key="status" :to="{name:'orders',query:{status}}">
          <strong>{{ counts[status] || 0 }}</strong>{{ label }}
        </router-link>
      </div>
    </el-card>
    <AddressBook v-else-if="tab==='addresses'" />
    <ProductMarks v-else :key="tab" :kind="tab" />
    <el-dialog :model-value="!!profile" title="编辑资料" width="min(430px,94vw)" @close="profile=null">
      <el-form v-if="profile" label-position="top" @submit.prevent="saveProfile">
        <el-avatar :size="76" :src="profile.avatar || undefined">{{ user.nickname.slice(0,1) }}</el-avatar>
        <el-button v-if="profile.avatar" text @click="profile.avatar=''">移除头像</el-button>
        <ImageUpload label="上传头像" @pending="uploads+=$event" @uploaded="profile.avatar=$event" />
        <el-form-item label="昵称"><el-input v-model.trim="profile.nickname" maxlength="50" show-word-limit /></el-form-item>
        <el-button type="primary" native-type="submit" :disabled="!profile.nickname || uploads>0" :loading="saving">保存资料</el-button>
      </el-form>
    </el-dialog>
    <el-dialog :model-value="!!password" title="修改密码" width="min(430px,94vw)" @close="password=null">
      <el-form v-if="password" label-position="top" @submit.prevent="changePassword">
        <el-form-item label="当前密码"><el-input v-model="password.currentPassword" type="password" autocomplete="current-password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="password.newPassword" type="password" autocomplete="new-password" placeholder="6–32 个字符" maxlength="32" show-password /></el-form-item>
        <el-form-item label="确认新密码"><el-input v-model="password.repeat" type="password" autocomplete="new-password" maxlength="32" show-password /></el-form-item>
        <el-button type="primary" native-type="submit" :loading="saving">保存并重新登录</el-button>
      </el-form>
    </el-dialog>
  </div>
</template>
<script setup>
import { demo } from '@/demo'
import { computed, ref, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'
import ImageUpload from '@/components/ImageUpload.vue'
import ProductMarks from '@/components/ProductMarks.vue'
import AddressBook from '@/components/AddressBook.vue'

const route = useRoute(), router = useRouter(), user = useUserStore(), cart = useCartStore()
const tabs = { profile:'订单概览', favorites:'我的收藏', history:'浏览足迹', addresses:'收货地址' }
const tab = computed(() => Object.hasOwn(tabs,route.query.tab) ? route.query.tab : 'profile')
const states = ['待支付','待发货','待收货','已完成','已取消','已退款','售后中']
const counts = ref({}), profile = ref(null), password = ref(null), saving = ref(false), uploads = ref(0)
watch(tab, async value => {
  if (value === 'profile') {
    const rows = await request.get('/user/summary')
    counts.value = Object.fromEntries(rows.map(row => [Number(row.status),row.total]))
  }
}, { immediate:true })
function openProfile() {
  profile.value = { nickname:user.nickname, avatar:user.user?.avatar || '' }
}
async function saveProfile() {
  if (uploads.value || saving.value || !profile.value.nickname) return
  saving.value = true
  try {
    await request.put('/user/profile',profile.value)
    await user.refreshUser()
    profile.value = null
    ElMessage.success('资料已保存')
  } catch { /* 已提示 */ } finally { saving.value = false }
}
async function changePassword() {
  const { currentPassword,newPassword,repeat } = password.value
  if (!currentPassword || newPassword.length < 6) return ElMessage.warning('请填写当前密码，新密码至少 6 位')
  if (newPassword !== repeat) return ElMessage.warning('两次输入的新密码不一致')
  if (saving.value) return
  saving.value = true
  try {
    await request.put('/user/password',{ currentPassword,newPassword })
    user.logout()
    cart.clear()
    ElMessage.success('密码已修改，请重新登录')
    router.replace('/login')
  } catch { /* 已提示 */ } finally { saving.value = false }
}
</script>
<style scoped>
.account-page { max-width:1000px }
.identity,.heading,nav { display:flex; align-items:center }
.identity { background:linear-gradient(120deg,var(--tint),#f7faff); gap:16px; border-radius:var(--radius); padding:26px; flex-wrap:wrap }
.identity div { flex:1; min-width:120px; overflow-wrap:anywhere }
.identity span,.summary,.heading a { color:var(--muted); font-size:14px; font-weight:400 }
.identity .el-button { margin:0 }
.el-avatar { background:var(--accent); font-size:24px; vertical-align:middle; color:white }
nav { flex-wrap:wrap; margin:20px 0; gap:clamp(12px,4vw,38px); font-size:15px; border-bottom:1px solid var(--line) }
nav a { padding:12px 0; border-bottom:3px solid transparent }
nav .selected,a:hover { color:var(--accent); border-color:var(--accent) }
.heading { justify-content:space-between }
.summary { display:grid; grid-template-columns:repeat(7,1fr); text-align:center; gap:16px 0 }
.summary strong { display:block; color:var(--accent); font-size:24px; margin-bottom:4px }
@media(max-width:660px) {
  .identity { padding:16px; gap:10px }
  .identity div { flex-basis:calc(100% - 80px) }
  nav { font-size:14px; gap:0; display:grid; grid-template-columns:repeat(3,1fr); text-align:center }
  .summary { grid-template-columns:repeat(4,1fr); font-size:13px }
}
</style>
