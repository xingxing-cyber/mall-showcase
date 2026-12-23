<template>
  <section class="panel">
    <div class="tools"><h2>系统公告</h2><el-button v-if="!$demo" class="end" type="primary" :icon="Plus" @click="title='';body='';show=true">发布公告</el-button></div>
    <p class="description">公告面向所有登录用户。发货、退款审核结果由系统自动发送，仅订单所属买家可见。</p>
    <el-skeleton v-if="loading" :rows="5" animated />
    <el-empty v-else-if="!rows.length" description="还没有发布过公告" />
    <article v-for="row in rows" :key="row.id">
      <header><h3>{{ row.title }}</h3><span class="status" :class="{good:!row.withdrawn}">{{ row.withdrawn?'已撤回':'已发布' }}</span></header>
      <p>{{ row.body }}</p>
      <footer><small>发布于 {{ time(row.created) }}<span v-if="row.withdrawn"> · 撤回于 {{ time(row.withdrawn) }}</span></small>
        <el-button v-if="!$demo && !row.withdrawn" type="danger" link :disabled="busy" @click="withdraw(row)">撤回公告</el-button></footer>
    </article>
    <el-pagination hide-on-single-page :current-page="page" :page-size="15" :total="total" layout="prev,pager,next" @current-change="load" />
  </section>
  <el-dialog title="发布系统公告" v-model="show" width="min(540px,94vw)" :close-on-click-modal="false">
    <el-form label-position="top"><el-form-item label="公告标题" required><el-input v-model.trim="title" maxlength="80" show-word-limit /></el-form-item>
      <el-form-item label="正文" required><el-input v-model.trim="body" type="textarea" :rows="7" maxlength="1000" show-word-limit /></el-form-item></el-form>
    <template #footer><el-button @click="show=false">取消</el-button><el-button type="primary" :loading="busy" :disabled="!title || !body" @click="publish">发布给所有用户</el-button></template>
  </el-dialog>
</template>
<script setup>
import { ref,onMounted } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api,confirm } from './api'
const rows=ref([]), total=ref(0), page=ref(1), loading=ref(true)
const show=ref(false), busy=ref(false), title=ref(''), body=ref('')
const time = t => t.replace('T',' ').slice(0,16)
async function load(pageNo) {
  loading.value=true
  try {
    const data=await api.get('/admin/announcements',{params:{pageNo}})
    rows.value=data.records
    total.value=data.total
    page.value=pageNo
  } finally { loading.value=false }
}
async function publish() {
  if(!await confirm('公告将出现在所有登录用户的消息中心，确认发布？')) return
  busy.value=true
  try {
    await api.post('/admin/announcements',{title:title.value,body:body.value})
    show.value=false
    ElMessage.success('公告已发布')
    await load(1)
  } catch { /* 已提示 */ } finally { busy.value=false }
}
async function withdraw(row) {
  if(!await confirm('撤回后用户将无法再查看这条公告，确认继续？')) return
  busy.value=true
  try {
    await api.put(`/admin/announcements/${row.id}/withdraw`)
    await load(page.value)
  } finally { busy.value=false }
}
onMounted(()=>load(1))
</script>
<style scoped>
.description { color:var(--muted); line-height:1.8; margin-bottom:18px }
article { border-top:1px solid var(--line); padding:20px 0; overflow-wrap:anywhere }
header,footer { display:flex; justify-content:space-between; align-items:center; gap:12px; flex-wrap:wrap }
article p { line-height:1.8; white-space:pre-wrap; margin:10px 0; color:#45536d }
</style>
