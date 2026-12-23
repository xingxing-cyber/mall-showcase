<template>
  <section class="panel records">
    <header>
      <div><h2>执行追踪 <small v-if="data">{{ number(data.total) }} 条</small></h2>
        <p>按导购回复查看模型与工具的执行顺序，跟进买家的加购结果。</p></div>
      <el-button :icon="Refresh" :loading="loading" @click="load(page)">刷新</el-button>
    </header>
    <form class="filters" @submit.prevent="load(1)">
      <router-link v-if="agent" to="/ai?tab=executions" aria-label="清除智能体筛选">智能体 #{{ agent }}{{ version?` · V${version}`:'' }} ×</router-link>
      <el-select v-model="days" aria-label="回复时间" @change="load(1)">
        <el-option v-for="d in [0,1,7,30,90]" :key="d" :label="d?`近 ${d} 天`:'全部时间'" :value="d" />
      </el-select>
      <el-select v-model="result" placeholder="执行结果" aria-label="执行结果" clearable @change="load(1)">
        <el-option v-for="(label,value) in results" :key="value" :label="label" :value="value" />
      </el-select>
      <el-select v-model="plan" placeholder="加购状态" aria-label="加购状态" clearable @change="load(1)">
        <el-option v-for="(label,value) in plans" :key="value" :label="label" :value="value" />
      </el-select>
      <el-input v-model.trim="task" placeholder="任务编号" aria-label="任务编号" inputmode="numeric" clearable @clear="load(1)" />
      <el-button native-type="submit" type="primary">查询</el-button>
      <el-button v-if="filtered" link @click="reset">重置</el-button>
    </form>
    <el-skeleton v-if="loading" animated :rows="6" />
    <el-empty v-else-if="!data" description="无法加载执行记录"><el-button @click="load(page)">重试</el-button></el-empty>
    <el-empty v-else-if="!data.total" :image-size="80" :description="filtered?'没有符合条件的任务':'开放智能体后，买家选择导购发起对话，回复保存后即可查看。'">
      <el-button v-if="filtered" @click="reset">清除筛选</el-button>
      <router-link v-else to="/ai?tab=agents">前往智能体管理 →</router-link>
    </el-empty>
    <template v-else>
      <div class="record labels"><span>任务 / 回复时间</span><span>执行结果</span><span>轮次与耗时</span><span>用量 / 估算费用</span><span>加购状态</span><span /></div>
      <button v-for="row in data.records" :key="row.id" class="record run" @click="selected=row.id">
        <span><strong>{{ row.name }}</strong> V{{ row.version }}<small>#{{ row.id }} · {{ stamp(row.created) }}</small></span>
        <span class="status" :class="tone(row.reason)">{{ reasons[row.reason] || row.reason }}</span>
        <span>{{ duration(row.elapsedMs) }}<small>{{ row.rounds }} 轮模型 · {{ row.tools }} 次工具</small></span>
        <span>{{ number(row.totalTokens) }} Token<small>{{ money(row.cost) }}</small></span>
        <span><span v-if="row.plan" class="decision" :class="row.plan.state">{{ plans[row.plan.state] }}</span><small v-else>未生成清单</small></span>
        <b>详情 →</b>
      </button>
      <el-pagination v-if="data.total>15" background :current-page="page" :page-size="15" :total="data.total" :pager-count="5" layout="total,prev,pager,next" @current-change="load" />
    </template>
  </section>
  <ExecutionDetail v-if="selected" :id="selected" @close="selected=null" @refresh="load(page)" />
</template>
<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { api } from '../api'
import { url } from './agent'
import { results, plans, reasons, number, money, duration, stamp, tone, validId } from './executions'
import ExecutionDetail from './ExecutionDetail.vue'

const router=useRouter(), query=useRoute().query, initial=query.agent
const agent=typeof initial==='string' && validId(initial) ? initial : undefined
const version=agent && validId(query.version) && +query.version<=2147483647 ? +query.version : undefined
const task=ref(''), days=ref([1,7,30,90].includes(+query.days)?+query.days:0)
const result=ref(query.result==='STOPPED'?'STOPPED':''), plan=ref('')
const filtered=computed(()=>agent || days.value || result.value || plan.value || task.value)
const page=ref(1), selected=ref(null), data=ref(null), loading=ref(true)
let revision=0
function reset(){
  if(agent) return router.replace('/ai?tab=executions')
  task.value=result.value=plan.value=''; days.value=0
  load(1)
}
async function load(n){
  if(task.value && !validId(task.value)) return ElMessage.warning('请输入有效的正整数任务编号')
  const request=++revision
  page.value=n; loading.value=true
  const params={pageNo:n,agent,version,days:days.value||undefined,id:task.value||undefined,
    result:result.value||undefined,plan:plan.value||undefined}
  try {
    const rows=await api.get(`${url}/executions`,{params})
    if(request!==revision) return
    if(n>1 && !rows.records.length) return load(1)
    data.value=rows
  } catch { if(request===revision) data.value=null }
  finally { if(request===revision) loading.value=false }
}
onMounted(()=>load(1))
</script>
<style scoped>
.records { --columns:minmax(195px,2.2fr) 1fr 1.15fr 1fr 1.1fr 52px }
header,.filters { display:flex; align-items:center; gap:10px; flex-wrap:wrap; margin-bottom:20px }
header { justify-content:space-between }
h2 small { font-weight:400; margin-left:6px }
p { color:var(--muted); margin:6px 0 0; font-size:13px; line-height:1.6 }
.filters .el-select { width:130px }
.filters .el-select:nth-last-of-type(2),.filters .el-input { width:156px }
.filters .el-button { margin:0 }
.filters a,.decision { display:inline-block; background:var(--soft); padding:5px 9px; font-size:13px; border-radius:8px }
a,.decision.PENDING,.run b { color:var(--accent) }
.decision.ADDED { color:#08794f; background:#ebf8f2 }
.run { background:transparent; font:inherit; font-variant-numeric:tabular-nums; color:var(--ink); text-align:left; width:100%; border:0; border-bottom:1px solid var(--line); cursor:pointer }
.run:hover { background:var(--row-hover) }
.run small { display:block; margin-top:4px; font-size:12px }
.run b { font-size:13px }
@media(max-width:1080px){
  .run { grid-template-columns:1fr 1fr }
  .run .status { grid-area:auto }
  .run>:nth-child(even) { text-align:right }
}
@media(max-width:660px){
  .filters .el-select,.filters .el-input { flex:1 1 40%; min-width:115px }
  .run>:first-child { grid-column:1/-1 }
  .run .status { justify-self:start; align-self:center }
  .run>:nth-child(odd) { text-align:right }
  .run>:nth-child(even),.run>:first-child { text-align:left }
  .run b { grid-column:1/-1; justify-self:end }
}
</style>
