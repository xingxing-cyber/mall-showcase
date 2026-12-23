<template>
  <section class="panel">
    <div class="tools"><el-button v-if="!$demo" type="primary" @click="openCreate">＋ 新建优惠券</el-button><small>每人每个活动限领一张，暂停发放不影响已领券。使用数含待付款订单。</small></div>
    <el-table v-loading="loading" :data="result.records" empty-text="还没有优惠券，点击上方按钮创建活动">
      <el-table-column label="活动 / 优惠" min-width="200">
        <template #default="{row}"><b>{{ row.title }}</b><small>{{ row.threshold ? `满 ${money(row.threshold)}` : '无门槛' }} · {{ row.kind==='fixed' ? `减 ${money(row.discount)}` : `${row.discount/10} 折` }}</small></template>
      </el-table-column>
      <el-table-column label="有效期" min-width="182"><template #default="{row}">{{ time(row.starts) }}<small>至 {{ time(row.ends) }}</small></template></el-table-column>
      <el-table-column label="已领 / 总量" min-width="136"><template #default="{row}">{{ row.claimed }} / {{ row.quota }}<small>已使用 {{ row.used }} 张</small></template></el-table-column>
      <el-table-column label="状态" width="104"><template #default="{row}"><el-tag :type="row.state==='发放中' ? 'success' : 'info'">{{ row.state }}</el-tag></template></el-table-column>
      <el-table-column v-if="!$demo" label="操作" width="150" fixed="right"><template #default="{row}">
        <el-button link type="primary" :disabled="row.state!=='发放中'" @click="openGrant(row)">发券</el-button>
        <el-button link type="primary" :disabled="row.state==='已结束' || busy" @click="toggle(row)">{{ row.enabled ? '暂停' : '恢复' }}发放</el-button>
      </template></el-table-column>
    </el-table>
    <el-pagination background layout="total,prev,pager,next" :page-size="15" :total="result.total" :current-page="page" @current-change="load" />
  </section>
  <el-dialog v-model="creating" title="新建优惠券" width="min(500px,94vw)" :close-on-click-modal="false">
    <el-form v-if="draft" label-position="top" @submit.prevent>
      <el-form-item label="活动名称" required><el-input v-model.trim="draft.title" maxlength="60" placeholder="如：新客满减券" /></el-form-item>
      <el-form-item label="优惠类型"><el-radio-group v-model="draft.kind" @change="draft.discount=draft.kind==='fixed'?10:90"><el-radio-button value="fixed">满减券</el-radio-button><el-radio-button value="percent">折扣券</el-radio-button></el-radio-group></el-form-item>
      <div class="pair">
        <el-form-item label="会员价门槛（元）"><el-input-number v-model="draft.threshold" :min="0" :max="99999999" :precision="2" controls-position="right" /></el-form-item>
        <el-form-item :label="draft.kind==='fixed' ? '减免金额（元）' : '支付比例（90 即九折）'"><el-input-number v-model="draft.discount" :precision="draft.kind==='fixed'?2:0" :min="draft.kind==='fixed'?0.01:1" :max="draft.kind==='fixed'?99999999:99" controls-position="right" /></el-form-item>
      </div>
      <el-form-item label="发放总量（自领和定向发券共享）"><el-input-number v-model="draft.quota" :min="1" :max="1000000" :precision="0" /></el-form-item>
      <el-form-item label="开始时间（北京时间）"><el-date-picker v-model="draft.starts" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" /></el-form-item>
      <el-form-item label="结束时间（北京时间）"><el-date-picker v-model="draft.ends" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" /></el-form-item>
      <small>门槛填 0 即无门槛。到期后不可使用，订单最低支付 ¥0.01。创建后不能更改面额和有效期。</small>
    </el-form>
    <template #footer><el-button @click="creating=false">取消</el-button><el-button type="primary" :loading="busy" @click="create">创建活动</el-button></template>
  </el-dialog>
  <el-dialog v-model="granting" title="定向发券" width="min(440px,94vw)">
    <p>给买家发放「{{ selected?.title }}」</p>
    <el-select v-model="recipient" remote filterable clearable :remote-method="search" :loading="searching" placeholder="输入买家账号或昵称搜索">
      <el-option v-for="u in buyers" :key="u.id" :value="u.id" :label="`${u.username} · ${u.nickname || '未命名'}（#${u.id}）`" :disabled="!!u.status" />
    </el-select>
    <template #footer><el-button @click="granting=false">取消</el-button><el-button type="primary" :disabled="!recipient" :loading="busy" @click="grant">确认发券</el-button></template>
  </el-dialog>
</template>
<script setup>
import { onMounted,ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api,confirm,money } from './api'
const page=ref(1), result=ref({records:[],total:0}), loading=ref(false), busy=ref(false)
const creating=ref(false), draft=ref(null), granting=ref(false), selected=ref(null)
const buyers=ref([]), recipient=ref(null), searching=ref(false)
const time=v=>String(v).replace('T',' ').slice(0,19)
const shanghai=days=>new Date(Date.now()+(days*24+8)*3600000).toISOString().slice(0,19)
async function load(pageNo) {
  loading.value=true
  try {
    result.value=await api.get('/admin/coupons',{params:{pageNo}})
    page.value=pageNo
  } finally { loading.value=false }
}
function openCreate() {
  draft.value={title:'',kind:'fixed',threshold:100,discount:10,quota:100,starts:shanghai(0),ends:shanghai(30)}
  creating.value=true
}
async function create() {
  const c=draft.value
  if(!c.title || c.threshold==null || !c.discount || !c.quota || !c.starts || !c.ends || c.ends<=c.starts) return ElMessage.warning('请完整填写活动信息并检查有效期')
  busy.value=true
  try {
    await api.post('/admin/coupons',c)
    ElMessage.success('活动已创建')
    creating.value=false
    await load(1)
  } finally { busy.value=false }
}
async function toggle(row) {
  if(!await confirm(`确定${row.enabled?'暂停':'恢复'}发放「${row.title}」？已领券不受影响。`)) return
  busy.value=true
  try {
    await api.put('/admin/coupons/'+row.id,{enabled:!row.enabled})
    await load(page.value)
  } finally { busy.value=false }
}
let seq=0
async function search(keyword) {
  const current=++seq
  searching.value=true
  try {
    const data=await api.get('/admin/users',{params:{keyword}})
    if(current===seq) buyers.value=data.records
  } finally { if(current===seq) searching.value=false }
}
function openGrant(row) {
  selected.value=row
  recipient.value=null
  buyers.value=[]
  granting.value=true
  search('')
}
async function grant() {
  busy.value=true
  try {
    await api.post(`/admin/coupons/${selected.value.id}/grant/${recipient.value}`)
    ElMessage.success('已发到买家券包')
    granting.value=false
    await load(page.value)
  } finally { busy.value=false }
}
onMounted(()=>load(1))
</script>
<style scoped>
small { display:block; margin-top:4px }
p { margin-bottom:16px; overflow-wrap:anywhere }
.pair { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:12px }
.pair .el-input-number { width:100% }
@media(max-width:460px){.pair{grid-template-columns:1fr; gap:0}}
</style>
