<template>
  <section class="semantic" aria-label="知识检索">
    <div class="row">
      <div class="heading">
        <el-icon><Connection /></el-icon><h3>知识检索</h3>
        <el-tag v-if="info && !error" size="small" :type="tone">{{ label }}</el-tag>
      </div>
      <el-button v-if="error" link type="primary" @click="load()">重新加载</el-button>
      <div v-else-if="info" class="buttons">
        <el-button :loading="working || preparing" :disabled="busy || !base.enabled || !info.eligible || info.eligible>5000" @click="prepare">
          {{ working?'正在构建':info.status==='FAILED'?'重试索引':info.indexId?'重建索引':'建立索引' }}
        </el-button>
        <el-button :icon="Search" type="primary" plain :loading="searching" :disabled="busy || (!searchable && !localAvailable)" @click="openSearch">检索测试</el-button>
      </div>
    </div>
    <p v-if="error">索引状态加载失败，文档仍可正常管理。</p>
    <p v-else-if="!info">正在读取索引状态…</p>
    <template v-else>
      <p v-if="working">{{ info.model }} · 已处理 {{ info.completed }} / {{ info.total }} 个片段</p>
      <p v-else-if="!base.enabled">知识库已停用，启用后可建立索引和测试检索。</p>
      <p v-else-if="info.status==='FAILED'" class="failure">{{ info.errorMessage }}（已处理 {{ info.completed }} / {{ info.total }}）</p>
      <p v-else-if="info.indexId && !info.compatible">原向量模型已停用、删除或更改，请恢复配置或重建索引。</p>
      <p v-else-if="!info.eligible">上传并启用文档后可建立索引。解析在本地完成，不调用模型。</p>
      <p v-else-if="info.status==='READY'">{{ info.model }} · {{ info.dimensions }} 维 · {{ info.indexed }} 个片段可用向量检索<span v-if="missing">，另有 {{ missing }} 个片段待重建</span></p>
      <p v-else>{{ info.eligible }} 个片段可直接用关键词检索。建立向量索引后可使用混合检索。</p>
      <el-progress v-if="working" :percentage="Math.floor(info.completed*100/info.total)" :show-text="false" :stroke-width="5" />
      <p v-if="info.eligible>5000" class="failure">每库最多为 5000 个片段建立索引或进行关键词检索，请拆分知识库或停用部分文档。</p>
    </template>
  </section>

  <el-dialog v-model="choosing" :title="target?.indexId?'重建向量索引':'建立向量索引'" width="min(510px,94vw)" :close-on-click-modal="false" destroy-on-close>
    <template v-if="choosing">
      <template v-if="models.length">
        <el-select v-model="profileId" placeholder="请选择向量模型" aria-label="向量模型">
          <el-option v-for="p in models" :key="p.id" :label="`${p.label} · ${p.model} #${p.id}`" :value="p.id" />
        </el-select>
        <p class="address">服务地址：{{ selected?.endpoint }}</p>
        <p>将「{{ base.name }}」中已启用、解析完成的 <b>{{ target.eligible }} 个片段</b>发送给该模型，可能产生费用。请确认内容可对外提供。</p>
        <p v-if="target.indexId" class="failure">将替换原索引，全量重新计算。构建期间仍可用本地关键词检索。若已用于买家客服，重建后需在「客服引用设置」重新发布。</p>
      </template>
      <p v-else>还没有已启用的向量模型。<router-link to="/ai?tab=models">前往模型管理 →</router-link></p>
    </template>
    <template #footer>
      <el-button :disabled="saving" @click="choosing=false">取消</el-button>
      <el-button v-if="models.length" type="primary" :disabled="!selected" :loading="saving" @click="build">确认发送并建立</el-button>
    </template>
  </el-dialog>

  <el-drawer v-model="testing" title="检索测试" size="min(600px,100vw)" destroy-on-close>
    <template v-if="testing">
      <h3>{{ base.name }}</h3>
      <el-form label-position="top" :disabled="searching" @submit.prevent="search">
        <div class="modes" role="group" aria-label="检索模式">
          <button v-for="m in modes" :key="m.id" type="button" :aria-pressed="mode===m.id"
                  :disabled="searching || (m.id==='KEYWORD' ? !localAvailable : !vectorAvailable)" @click="mode=m.id">{{ m.name }}</button>
        </div>
        <p v-if="local" class="address">本地 BM25 检索全部启用且已解析的片段，不调用外部模型。{{ !vectorAvailable?'建立有效向量索引后可选其他模式。':'' }}</p>
        <p v-else class="address">仅检索已建立索引的片段。问题将发送给 {{ target.model }}（{{ target.endpoint }}），可能产生费用。</p>
        <el-form-item label="测试问题"><el-input v-model="query" type="textarea" :rows="3" placeholder="例如：买了东西不喜欢怎么办？" maxlength="500" show-word-limit /></el-form-item>
        <div class="filters">
          <el-form-item label="返回条数（1–10）"><el-input-number v-model="topK" :min="1" :max="10" :precision="0" controls-position="right" /></el-form-item>
          <el-form-item v-if="!local" label="最低向量相似度"><el-input-number v-model="minScore" :min="-1" :max="1" :step="0.05" :precision="2" controls-position="right" /></el-form-item>
        </div>
        <div v-if="mode==='HYBRID'" class="weight">
          <div class="row"><span>关键词 {{ weight }}%</span><span>向量 {{ 100-weight }}%</span></div>
          <input v-model.number="weight" type="range" aria-label="关键词权重" min="1" max="99" :disabled="searching">
          <small>先按向量相似度过滤，再按两项权重排序。综合分不是正确率。</small>
        </div>
        <el-button type="primary" native-type="submit" :icon="Search" :loading="searching" :disabled="!valid">开始检索</el-button>
      </el-form>
      <div v-if="hits" aria-live="polite">
        <el-empty v-if="!hits.length" :image-size="80" :description="local?'未找到匹配关键词，试试换个问法':'没有匹配片段，试试降低最低相似度或换个问法'" />
        <p v-else class="summary">匹配到 {{ hits.length }} 个片段 · 仅测试检索，不生成客服回答</p>
        <article v-for="(hit,i) in hits" :key="`${hit.documentId}-${hit.seq}`">
          <div class="row"><strong class="source">{{ i+1 }}. {{ hit.filename }} · 片段 {{ hit.seq }}</strong>
            <el-tag size="small">{{ mode==='HYBRID'?'综合分':local?'BM25':'相似度' }} {{ hit.score.toFixed(4) }}</el-tag>
          </div>
          <KnowledgePassage :content="hit.content" />
          <small v-if="hit.similarity!=null" class="scores">向量相似度 {{ hit.similarity.toFixed(4) }} · BM25 {{ hit.keywordScore.toFixed(2) }}</small>
        </article>
      </div>
    </template>
  </el-drawer>
</template>
<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Connection, Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api } from './api'
import KnowledgePassage from './KnowledgePassage.vue'

const emit=defineEmits(['rebuilt'])
const props=defineProps({base:{type:Object,required:true},busy:Boolean})
const url=`/admin/knowledge/${props.base.id}` // 父组件以知识库 ID 为 key
const info=ref(null), error=ref(false), target=ref(null)
const preparing=ref(false), choosing=ref(false), saving=ref(false), models=ref([]), profileId=ref(null)
const testing=ref(false), searching=ref(false), query=ref(''), topK=ref(3), minScore=ref(0.3), hits=ref(null)
const modes=[{id:'HYBRID',name:'混合检索'},{id:'KEYWORD',name:'关键词'},{id:'VECTOR',name:'纯向量'}]
const mode=ref('KEYWORD'), weight=ref(55)
const local=computed(()=>mode.value==='KEYWORD')
const localAvailable=computed(()=>props.base.enabled && info.value?.eligible>0 && info.value.eligible<=5000)
const selected=computed(()=>models.value.find(p=>p.id===profileId.value))
const working=computed(()=>['QUEUED','RUNNING'].includes(info.value?.status))
const missing=computed(()=>info.value.eligible-info.value.indexed)
const searchable=computed(()=>props.base.enabled && info.value?.status==='READY' && info.value.compatible && info.value.indexed>0)
const vectorAvailable=computed(()=>searchable.value && target.value?.indexId===info.value.indexId)
const valid=computed(()=>query.value.trim() && Number.isInteger(topK.value) &&
  (local.value ? localAvailable.value : vectorAvailable.value && Number.isFinite(minScore.value)))
watch([mode,query,topK,minScore,weight],()=>{ hits.value=null })
const label=computed(()=>{
  if(!props.base.enabled) return '已停用'
  if(info.value.status==='READY') return !info.value.compatible?'模型不可用':missing.value?'待更新':'已就绪'
  return {NONE:'未建向量索引',QUEUED:'排队中',RUNNING:'构建中',FAILED:'构建失败'}[info.value.status]
})
const tone=computed(()=>info.value.status==='FAILED'?'danger':working.value?'primary':searchable.value && !missing.value?'success':'info')
let timer, revision=0, disposed=false
async function load(){
  clearTimeout(timer)
  const id=++revision
  try {
    const data=await api.get(`${url}/index`,{silent:true})
    if(id!==revision) return
    error.value=false
    info.value=data
    if(working.value) timer=setTimeout(load,1500)
  } catch { if(id===revision) error.value=true }
}
watch(()=>props.base,load,{immediate:true})
onBeforeUnmount(()=>{disposed=true; clearTimeout(timer); revision++})
async function prepare(){
  if(preparing.value || working.value) return
  preparing.value=true
  try {
    const catalog=await api.get('/admin/ai-settings/models')
    if(disposed || working.value) return
    target.value=info.value
    models.value=catalog.profiles.filter(p=>p.enabled && p.kind==='EMBEDDING')
    profileId.value=models.value.find(p=>p.id===target.value.profileId)?.id ?? models.value[0]?.id
    choosing.value=true
  } catch { /* 统一提示 */ } finally { preparing.value=false }
}
async function build(){
  if(!selected.value || saving.value) return
  saving.value=true
  const {id,endpoint,model}=selected.value
  try {
    await api.post(`${url}/index`,{profileId:id,endpoint,model,snapshot:target.value.snapshot})
    emit('rebuilt')
    ElMessage.success('索引已加入队列')
  } catch { /* 刷新已变化的文档快照 */ }
  finally {
    choosing.value=false
    if(!disposed) await load()
    saving.value=false
  }
}
function openSearch(){
  if(searching.value) return
  query.value=''
  target.value=info.value
  mode.value=searchable.value?'HYBRID':'KEYWORD'
  hits.value=null
  testing.value=true
}
async function search(){
  if(!valid.value || searching.value) return
  searching.value=true
  hits.value=null
  try {
    const input={mode:mode.value,query:query.value.trim(),topK:topK.value}
    if(!local.value) Object.assign(input,{indexId:target.value.indexId,minScore:minScore.value})
    if(mode.value==='HYBRID') input.keywordWeight=weight.value
    const result=await api.post(`${url}/search`,input,{timeout:90000})
    if(testing.value && input.mode===mode.value) hits.value=result
  } catch { if(!disposed) await load() }
  finally { searching.value=false }
}
</script>
<style scoped>
.semantic,article { margin:16px 0 24px; padding:16px; background:var(--soft); border:1px solid var(--line); border-radius:12px }
.row,.heading,.buttons { display:flex; align-items:center; gap:10px; flex-wrap:wrap }
.row { justify-content:space-between }
.heading .el-icon,a { color:var(--accent) }
.buttons .el-button { margin:0 }
p { line-height:1.7; margin:12px 0 0; overflow-wrap:anywhere }
.semantic p,.address { font-size:13px; color:var(--muted) }
.address { margin:10px 0 20px }
p.failure { color:var(--el-color-danger) }
.el-progress { margin-top:10px }
.filters { display:grid; grid-template-columns:repeat(auto-fit,minmax(178px,1fr)); gap:0 14px }
.el-input-number { width:100% }
article { margin-bottom:0 }
.modes { display:grid; grid-template-columns:repeat(3,1fr); gap:5px; margin-top:18px; padding:4px; border-radius:10px; background:var(--soft) }
.modes button { border:none; background:none; color:var(--ink); padding:9px 0; font:inherit; font-size:14px; cursor:pointer; border-radius:8px }
.modes button[aria-pressed=true] { background:var(--accent); color:white }
.modes button:disabled { opacity:.5; cursor:not-allowed }
.weight { font-size:14px; margin-bottom:16px }
.weight input { width:100%; accent-color:var(--accent); margin:10px 0 }
.weight small,.scores,.summary { font-size:13px; line-height:1.6; color:var(--muted) }
.summary { margin-top:24px }
.source { font-size:13px; color:var(--muted); font-weight:500 }
.scores { display:block; margin-top:10px; padding-top:10px; border-top:1px solid var(--line); font-variant-numeric:tabular-nums }
strong,h3 { overflow-wrap:anywhere }
</style>
