<template>
  <div class="page-container inbox">
    <header>
      <h1 class="page-title">消息中心</h1>
      <div><el-button text :disabled="busy || loading" @click="refresh">刷新</el-button>
        <el-button v-if="!demo" text type="primary" :disabled="!inbox.unread || busy" @click="mark()">全部已读</el-button></div>
    </header>
    <el-tabs v-model="tab" @tab-change="load(1)">
      <el-tab-pane label="全部消息" name="all" />
      <el-tab-pane :label="`未读 (${inbox.unread})`" name="unread" />
    </el-tabs>
    <el-skeleton v-if="loading" :rows="5" animated />
    <el-empty v-else-if="!records.length" :description="failed?'消息加载失败':tab==='all'?'暂无消息':'消息都读完了'">
      <el-button v-if="failed" @click="load(1)">重试</el-button>
    </el-empty>
    <article v-for="row in records" v-else :key="row.id" :class="{unread:!row.readAt}">
      <el-icon class="icon"><component :is="icons[row.kind]" /></el-icon>
      <div class="copy">
        <header><h2>{{ row.title }}</h2><time>{{ row.created.replace('T',' ').slice(0,16) }}</time></header>
        <p>{{ row.body }}</p>
        <div class="actions">
          <el-button v-if="row.kind==='coupon'" link type="primary" :disabled="busy" @click="openLink(row)">查看我的优惠券 →</el-button>
          <el-button v-if="row.orderNo" link type="primary" :disabled="busy" @click="openLink(row)">查看订单 {{ row.orderNo }} →</el-button>
          <el-button v-if="!demo && !row.readAt" link :disabled="busy" @click="mark(row)">标为已读</el-button>
          <small v-else-if="row.readAt">已读</small>
        </div>
      </div>
    </article>
    <el-pagination hide-on-single-page :current-page="page" :total="total" :page-size="15" layout="prev,pager,next" @current-change="load" />
  </div>
</template>
<script setup>
import { demo } from '@/demo'
import { onMounted,onUnmounted,ref } from 'vue'
import { useRouter } from 'vue-router'
import { Ticket, Bell, Van, RefreshLeft } from '@element-plus/icons-vue'
import { useInbox } from '@/stores/inbox'
import request from '@/utils/request'
const inbox = useInbox(), router = useRouter()
const icons = {flash:Ticket,coupon:Ticket,notice:Bell,shipment:Van,refund:RefreshLeft}
const tab = ref('all'), page = ref(1), records = ref([]), total = ref(0)
const loading = ref(true), busy = ref(false), failed = ref(false)
let latest = 0
async function load(pageNo) {
  const id = ++latest
  loading.value = true
  failed.value = false
  try {
    const data = await request.get('/messages',{params:{pageNo,unreadOnly:tab.value==='unread'}})
    if (id!==latest) return
    if (pageNo>1 && !data.records.length) return load(1)
    records.value = data.records
    total.value = data.total
    page.value = pageNo
  } catch {
    if (id===latest) { failed.value=true; records.value=[]; total.value=0 }
  } finally { if (id===latest) loading.value = false }
}
async function mark(row) {
  busy.value = true
  try {
    await request.put(row ? `/messages/${row.id}/read` : '/messages/read-all')
    await Promise.all([load(page.value),inbox.refresh()])
  } catch { /* 已提示 */ } finally { busy.value=false }
}
async function openLink(row) {
  if (!demo && !row.readAt) await mark(row)
  router.push(row.kind==='coupon' ? '/coupons?mine=1' : `/orders/${row.orderNo}`)
}
function refresh() {
  if (!busy.value) { load(page.value); inbox.refresh() }
}
onMounted(() => {
  refresh()
  window.addEventListener('focus', refresh)
})
onUnmounted(() => window.removeEventListener('focus', refresh))
</script>
<style scoped>
.inbox { max-width:920px }
header,article,.actions { display:flex; gap:12px; align-items:center; justify-content:space-between; flex-wrap:wrap }
.page-title { margin:0 } .inbox>header { margin-bottom:16px }
article { align-items:flex-start; flex-wrap:nowrap; border-bottom:1px solid var(--line); padding:20px 0; gap:16px }
.copy { flex:1; min-width:0; overflow-wrap:anywhere }
.icon { background:var(--soft); color:var(--muted); width:42px; height:42px; border-radius:14px; font-size:21px }
.unread .icon { background:var(--tint); color:var(--accent) }
.unread h2::before { content:''; display:inline-block; width:7px; height:7px; border-radius:50%; margin-right:8px; background:var(--accent); vertical-align:middle }
h2 { font-size:17px } time,small { font-size:13px; color:var(--muted) }
p { white-space:pre-wrap; font-size:15px; color:#45536d; line-height:1.75; margin:9px 0 12px }
.actions > :last-child { margin-left:auto } .el-pagination { margin-top:24px }
@media(max-width:500px) { article { gap:10px } header { gap:5px } .icon { width:32px; height:32px } }
</style>
