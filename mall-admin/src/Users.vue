<template>
  <section class="panel">
    <div class="tools">
      <el-input v-model.trim="keyword" :prefix-icon="Search" placeholder="搜索用户名或昵称" clearable @keyup.enter="search" @clear="search" />
      <el-button @click="search">查询</el-button>
      <ExportButton class="end" resource="users" name="买家" :params="filters" :disabled="loading || !result.total" />
    </div>
    <div v-loading="loading" class="records users" role="table" aria-label="买家列表">
      <div class="record labels" role="row"><span v-for="title in ['买家','注册时间','订单数','状态','操作']" :key="title" role="columnheader">{{ title }}</span></div>
      <div v-for="row in result.records" :key="row.id" class="record" role="row">
        <div role="cell" class="buyer">
          <el-avatar :src="row.avatar || undefined">{{ (row.nickname || row.username).slice(0,1) }}</el-avatar>
          <div><b>{{ row.nickname || row.username }}</b><small>{{ auth.demo ? (row.id < 0 ? `示例买家 · ${row.username}` : '我的体验账号') : `${row.username} · ID ${row.id}` }}</small></div>
        </div>
        <span role="cell" class="time">{{ time(row.createTime) }}</span>
        <span role="cell" class="count">{{ row.orderCount }} <span class="compact-label">笔订单</span></span>
        <span role="cell" class="status" :class="Number(row.status) ? 'alert' : 'good'">{{ Number(row.status) ? '已禁用' : '正常' }}</span>
        <div role="cell" class="actions">
          <el-button link type="primary" @click="view(row)">交易记录</el-button>
          <el-button v-if="!$demo" link :type="Number(row.status)?'primary':'danger'" :loading="changing===row.id" @click="change(row)">{{ Number(row.status) ? '启用' : '禁用' }}</el-button>
        </div>
      </div>
    </div>
    <el-empty v-if="!loading && !result.total" :description="failed?'加载失败，请重试':'没有找到买家'" />
    <el-pagination background :pager-count="5" :page-size="15" :total="result.total" :current-page="page" layout="total,prev,pager,next" @current-change="load" />
  </section>
  <el-drawer v-model="show" title="交易记录" size="min(520px,100vw)">
    <h2>{{ auth.demo ? buyer.nickname : buyer.username }} · {{ orders.length }} 笔订单</h2>
    <article v-for="row in orders" :key="row.orderNo">
      <div><b>{{ row.orderNo }}</b><small>{{ time(row.createTime) }}</small></div>
      <div><b>{{ money(row.payAmount) }}</b><small>{{ states[Number(row.status)] }}</small></div>
    </article>
    <el-empty v-if="!orders.length" description="暂无交易记录" />
  </el-drawer>
</template>
<script setup>
import { ref } from 'vue'
import { usePage } from './usePage'
import ExportButton from './ExportButton.vue'
import { states } from './orderStates'
import { Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api,confirm,money, useAuth } from './api'
const auth = useAuth()
const keyword = ref('')
const { data:result, filters, page, loading, failed, search, load } = usePage('/admin/users', () => ({keyword:keyword.value}))
const show = ref(false), buyer = ref({}), orders = ref([]), changing = ref(null)

const time = value => String(value).replace('T',' ').slice(0,19)
async function view(row) {
  orders.value = await api.get(`/${auth.demo ? 'demo' : 'admin'}/users/${row.id}/orders`)
  buyer.value = row
  show.value = true
}
async function change(row) {
  const status = Number(row.status) ? 0 : 1
  if (!await confirm(status ? `禁用「${row.username}」？该买家将退出登录且无法再登录。` : `重新启用「${row.username}」？`)) return
  changing.value = row.id
  try {
    await api.put(`/admin/users/${row.id}/status`,{status})
    ElMessage.success(status ? '买家已禁用' : '买家已启用')
    await load(page.value)
  } finally { changing.value = null }
}
</script>
<style scoped>
.users { --columns:1.5fr 1.2fr .6fr .65fr 128px }
.buyer,article { display:flex; align-items:center; gap:12px }
.el-avatar { background:var(--tint); color:var(--accent); flex-shrink:0 }
small,.time { color:var(--muted) }
small { display:block; margin-top:4px }
article { justify-content:space-between; border-bottom:1px solid var(--line); padding:18px 0; overflow-wrap:anywhere }
article div:last-child { text-align:right; flex-shrink:0 }
h2 { overflow-wrap:anywhere }
@media(max-width:1080px) {
  .users .record { grid-template-columns:minmax(0,1fr) auto; grid-template-areas:'buyer status' 'time time' 'count actions' }
  .buyer { grid-area:buyer } .time { grid-area:time; font-size:13px } .count { grid-area:count }
}
</style>
