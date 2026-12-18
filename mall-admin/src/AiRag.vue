<template>
  <section class="panel rag">
    <div class="row">
      <el-icon :size="20"><ChatDotRound /></el-icon>
      <h3>买家客服</h3>
      <el-tag v-if="config" :type="!config.enabled?'info':live?'success':'warning'" size="small">{{ !config.enabled?'未开启':live?'引用中':'待确认' }}</el-tag>
      <span class="muted">{{ summary }}</span>
    </div>
    <div class="row">
      <AiRagEvaluation :base="current" :busy="busy" />
      <el-button link @click="showLogs">检索日志</el-button>
      <el-button v-if="failed" @click="refresh">重新加载</el-button>
      <el-button v-else type="primary" plain :disabled="!config || busy" @click="open">客服引用设置</el-button>
    </div>
  </section>
  <el-drawer v-model="editing" title="客服引用设置" size="min(490px,100vw)" destroy-on-close>
    <el-form v-if="editing" label-position="top" :disabled="saving" @submit.prevent="save">
      <div class="row apart"><b>自动检索商城知识</b><el-switch v-model="form.enabled" aria-label="自动检索商城知识" /></div>
      <p class="muted">全商城共用一个已审核的索引。关闭后恢复原客服模式，历史回答保留，参考资料不再展示。</p>
      <template v-if="form.enabled">
        <el-form-item label="对买家公开的知识库">
          <el-select v-model="form.baseId" placeholder="请选择已建立索引的知识库" @change="inspect">
            <el-option v-for="base in bases" :key="base.id" :label="base.name" :value="base.id" :disabled="!base.enabled" />
          </el-select>
        </el-form-item>
        <p v-if="checking" class="muted">正在核对索引…</p>
        <p v-else-if="available" class="meta">索引 #{{ candidate.indexId }} · {{ candidate.model }} · {{ candidate.indexed }} 个可用片段<br>{{ candidate.endpoint }}</p>
        <p v-else class="warning">请先启用知识库，建立索引并确保向量模型可用。</p>
        <div class="fields">
          <el-form-item label="最多引用（1–5 条）"><el-input-number v-model="form.topK" :min="1" :max="5" :precision="0" controls-position="right" /></el-form-item>
          <el-form-item label="最低向量相似度"><el-input-number v-model="form.minScore" :min="0" :max="1" :step="0.05" :precision="2" controls-position="right" /></el-form-item>
        </div>
        <el-form-item :label="`关键词 ${form.keywordWeight}% · 向量 ${100-form.keywordWeight}%`"><el-slider v-model="form.keywordWeight" :min="1" :max="99" /></el-form-item>
        <p class="muted">引用条数是上限，系统会按问题要点重排并保留相关片段。未命中关键词的片段至少需达到 0.65 相似度。未找到依据或检索失败时，客服会请买家联系商家。</p>
        <p class="notice">只发布可公开的资料。买家问题会发送给向量服务，命中的正文会发送给聊天模型（包括备用模型），可能产生费用。买家可以展开查看文件名及片段原文。重建索引后需重新发布。</p>
      </template>
    </el-form>
    <template #footer>
      <el-button :disabled="saving" @click="editing=false">取消</el-button>
      <el-button type="primary" :loading="saving" :disabled="!valid" @click="save">{{ form.enabled?'确认发布':'保存设置' }}</el-button>
    </template>
  </el-drawer>
  <el-drawer v-model="logging" title="买家客服 · 检索日志" size="min(540px,100vw)" destroy-on-close>
    <div class="row apart"><span class="muted">最近 50 次检索 · 不记录买家问题及原文</span><el-button link type="primary" :loading="reading" @click="showLogs">刷新</el-button></div>
    <p v-if="logError" class="warning">日志读取失败，请刷新重试。</p>
    <el-empty v-else-if="!reading && !logs.length" description="还没有客服检索记录" />
    <article v-for="item in logs" :key="item.id">
      <div class="row apart">
        <b>{{ outcomes[item.outcome] || item.outcome }}{{ item.followUp?' · 追问':'' }}</b>
        <small>{{ item.created.replace('T',' ') }}</small>
      </div>
      <p>{{ item.baseName || '原库已移除' }} · 索引 {{ item.indexId?'#'+item.indexId:'未绑定' }} · 阈值 {{ item.minScore }} · {{ item.elapsedMs }} ms</p>
      <div v-if="item.hitCount" class="matches">文档 ID / 片段 · 初筛综合分 · 相似度<br>{{ item.matchInfo }}</div>
    </article>
  </el-drawer>
</template>
<script setup>
import { ref, computed, watch } from 'vue'
import { ChatDotRound } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api, confirm } from './api'
import AiRagEvaluation from './AiRagEvaluation.vue'

const props=defineProps({bases:Array,current:Object,busy:Boolean})
const url='/admin/knowledge/rag'
const config=ref(null), failed=ref(false), live=ref(false), editing=ref(false), saving=ref(false)
const candidate=ref(null), checking=ref(false), form=ref({}), logging=ref(false), reading=ref(false), logs=ref([]), logError=ref(false)
const outcomes={HIT:'已命中',MISS:'未命中',UNAVAILABLE:'索引或模型不可用',CHANGED:'配置已变化',ERROR:'检索异常'}
const published=computed(()=>props.bases.find(b=>b.id===config.value?.baseId))
const summary=computed(()=>{
  if(failed.value) return '引用设置读取失败'
  if(!config.value) return '正在读取设置…'
  if(!config.value.enabled) return '发布知识库后，买家可在回答下方查看参考资料'
  if(!live.value) return '请检查知识库和模型状态，重建索引后需重新发布'
  return `${published.value?.name} · 最多引用 ${config.value.topK} 条`
})
const ready=state=>state?.status==='READY' && state.compatible && state.indexed>0
const available=computed(()=>!checking.value && ready(candidate.value) && props.bases.some(b=>b.id===form.value.baseId && b.enabled))
const valid=computed(()=>!form.value.enabled || (available.value && Number.isInteger(form.value.topK) && Number.isFinite(form.value.minScore)))
const getIndex=id=>api.get(`/admin/knowledge/${id}/index`,{silent:true})
let revision=0, selection=0
async function refresh(){
  const id=++revision
  try {
    const data=await api.get(url,{silent:true})
    if(id!==revision) return
    config.value=data
    failed.value=false
    live.value=false
    if(data.enabled && data.indexId && published.value?.enabled){
      const index=await getIndex(data.baseId).catch(()=>null)
      if(id===revision) live.value=ready(index) && data.indexId===index.indexId
    }
  } catch { if(id===revision) failed.value=true }
}
watch(()=>props.bases,refresh,{immediate:true})
defineExpose({refresh})
async function inspect(){
  const id=++selection
  candidate.value=null
  checking.value=true
  try {
    const index=form.value.baseId?await getIndex(form.value.baseId):null
    if(id===selection) candidate.value=index
  } catch { /* 不允许发布未验证的索引 */ } finally { if(id===selection) checking.value=false }
}
function open(){
  form.value={...config.value,baseId:published.value?.id ?? props.current?.id}
  editing.value=true
  inspect()
}
async function save(){
  if(!valid.value || saving.value) return
  saving.value=true
  try {
    const data={...form.value,indexId:form.value.enabled?candidate.value.indexId:null}
    if(data.enabled){
      const name=props.bases.find(b=>b.id===data.baseId).name
      if(!await confirm(`确认将「${name}」索引 #${data.indexId} 用于全商城客服？该索引中启用的文档（含以后恢复启用的文档）可被买家查看，问题和命中内容将按说明发送给模型。`)) return
    }
    await api.put(url,data)
    editing.value=false
    ElMessage.success(data.enabled?'客服引用已发布':'客服引用已关闭')
  } catch { /* 请求失败保留表单，可关闭后重新打开 */ } finally { saving.value=false; await refresh() }
}
async function showLogs(){
  if(reading.value) return
  logging.value=true
  reading.value=true
  logError.value=false
  try { logs.value=await api.get(url+'/logs') }
  catch { logs.value=[]; logError.value=true } finally { reading.value=false }
}
</script>
<style scoped>
.rag,.row { display:flex; align-items:center; flex-wrap:wrap; gap:10px }
.rag,.apart { justify-content:space-between }
.rag { margin-bottom:16px; padding:16px 22px }
.rag .el-icon,.meta { color:var(--accent) }
.muted,p,.matches,small { font-size:13px; color:var(--muted); line-height:1.75; overflow-wrap:anywhere }
p { margin:10px 0 20px }
.fields { display:grid; grid-template-columns:repeat(auto-fit,minmax(150px,1fr)); gap:12px }
.fields .el-input-number { width:100% }
.warning { color:var(--el-color-warning-dark-2) }
.notice,.matches { padding:12px 14px; background:var(--soft); border-radius:10px; white-space:pre-line }
article { border-top:1px solid var(--line); margin-top:16px; padding-top:16px }
article p { margin:6px 0 }
</style>
