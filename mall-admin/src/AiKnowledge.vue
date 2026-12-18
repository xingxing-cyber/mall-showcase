<template>
  <AiRag ref="rag" :bases="bases" :current="current" :busy="busy || loading" />
  <el-skeleton v-if="loading && !bases.length" :rows="6" animated />
  <el-empty v-else-if="failed" class="panel" description="知识库加载失败">
    <el-button @click="load()">重新加载</el-button>
  </el-empty>
  <section v-else-if="!current" class="panel welcome">
    <el-icon class="book" :size="32"><Collection /></el-icon>
    <h2>创建第一个知识库</h2>
    <p>把商品说明、配送政策或售后规则整理到不同的知识库。<br>上传文档后，系统会自动提取正文并拆成可以预览的片段。</p>
    <el-button type="primary" :icon="Plus" @click="edit()">新建知识库</el-button>
    <small>上传和解析不调用模型。建立索引需另行确认。</small>
  </section>
  <div v-else class="knowledge">
    <section class="panel libraries">
      <div class="bar">
        <h2>知识库 · {{ bases.length }}</h2>
        <el-button link type="primary" :icon="Plus" :disabled="busy" @click="edit()">新建</el-button>
      </div>
      <div class="choices">
        <button v-for="item in bases" :key="item.id" :aria-pressed="item.id===current.id" :disabled="busy" @click="load(item.id,1)">
          <el-icon :size="19"><FolderOpened /></el-icon>
          <span><b>{{ item.name }}</b><small>{{ item.documentCount }} 份文档 · {{ item.chunkCount }} 个片段</small></span>
          <small v-if="!item.enabled">停用</small>
        </button>
      </div>
    </section>
    <section class="panel library">
      <div class="bar">
        <div class="title"><h2>{{ current.name }}</h2><el-tag :type="current.enabled?'success':'info'" size="small">{{ current.enabled?'已启用':'已停用' }}</el-tag></div>
        <div class="actions">
          <el-button link :disabled="busy" @click="edit(current)">编辑</el-button>
          <el-button link type="danger" :disabled="busy" @click="removeBase(current)">删除知识库</el-button>
        </div>
      </div>
      <p v-if="current.description" class="description">{{ current.description }}</p>
      <AiKnowledgeIndex @rebuilt="rag?.refresh()" :key="current.id" :base="current" :busy="busy || loading" />
      <div class="bar">
        <h3>文档列表 <small>{{ total }} 份 · {{ current.chunkCount }} 个片段</small></h3>
        <input ref="picker" type="file" hidden accept=".pdf,.doc,.docx,.txt,.md,.markdown" @change="upload">
        <el-button type="primary" :icon="Upload" :disabled="busy || loading" :loading="uploading" @click="picker.click()">上传文档</el-button>
      </div>
      <small class="limits">支持 PDF、Word、TXT 和 Markdown，单个文件不超过 3 MB。文本请使用 UTF-8，扫描件需先识别文字。</small>
      <div v-loading="loading" class="documents">
        <article v-for="doc in documents" :key="doc.id" class="doc">
          <span class="format">{{ doc.filename.split('.').pop().toUpperCase().replace('MARKDOWN','MD') }}</span>
          <div class="details">
            <b>{{ doc.filename }}</b>
            <small>文档 #{{ doc.id }} · {{ size(doc.fileSize) }} · {{ doc.created.replace('T',' ').slice(0,16) }}</small>
            <small v-if="doc.errorMessage" class="error">{{ doc.status==='READY'?'重新切片失败，已保留原片段：':'' }}{{ doc.errorMessage }}</small>
          </div>
          <div class="state">
            <el-tag v-if="doc.status==='READY'" type="success" size="small">已完成</el-tag>
            <el-tag v-else-if="doc.status==='FAILED'" type="danger" size="small">处理失败</el-tag>
            <el-tag v-else size="small">{{ steps[doc.status] }}</el-tag>
            <small v-if="doc.status==='READY'">{{ doc.chunkCount }} 个片段</small>
          </div>
          <div class="actions">
            <el-switch :model-value="!!doc.enabled" :disabled="busy" :aria-label="doc.filename+' 启用状态'" inline-prompt active-text="启用" inactive-text="停用" @change="toggle(doc,$event)" />
            <el-button v-if="doc.status==='FAILED'" link type="primary" :disabled="busy" @click="retry(doc)">重试</el-button>
            <el-button v-else link type="primary" :disabled="busy || doc.status!=='READY'" @click="preview(doc)">预览</el-button>
            <el-button v-if="doc.status==='READY'" link :disabled="busy" @click="resplit(doc)">重新切片</el-button>
            <el-button link type="danger" :disabled="busy" @click="removeDoc(doc)">删除</el-button>
          </div>
        </article>
        <el-empty v-if="!total" :image-size="80" description="还没有文档，上传后会自动解析并切片" />
      </div>
      <el-pagination v-if="total>15" background layout="prev,pager,next" :pager-count="5" :current-page="page" :page-size="15" :total="total" @current-change="load(current.id,$event)" />
    </section>
  </div>
  <el-dialog v-model="editing" :title="form.id?'编辑知识库':'新建知识库'" width="min(480px,94vw)" :close-on-click-modal="false" destroy-on-close>
    <el-form label-position="top" :disabled="busy" @submit.prevent="save">
      <el-form-item label="知识库名称" required><el-input v-model="form.name" maxlength="60" placeholder="例如：退换货与售后规则" /></el-form-item>
      <el-form-item label="简介"><el-input v-model="form.description" type="textarea" :rows="3" maxlength="300" show-word-limit placeholder="说明适用范围，方便后续维护" /></el-form-item>
      <el-form-item label="知识库状态"><el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button :disabled="busy" @click="editing=false">取消</el-button>
      <el-button type="primary" :loading="busy" :disabled="!form.name.trim()" @click="save">{{ form.id?'保存':'创建' }}</el-button>
    </template>
  </el-dialog>
  <el-drawer v-model="showPreview" title="文档片段" size="min(640px,100vw)" destroy-on-close>
    <template v-if="selected">
      <h2>{{ selected.filename }}</h2>
      <p class="description">{{ selected.charCount }} 字 · {{ selected.chunkCount }} 个片段 · 按标题与问答切片，长段落保留部分重叠内容</p>
      <el-skeleton v-if="reading" :rows="6" animated />
      <el-empty v-else-if="!pieces.length" description="未能加载片段"><el-button @click="read(chunkPage)">重试</el-button></el-empty>
      <div v-else ref="pieceList">
        <article class="piece" v-for="piece in pieces" :key="piece.seq">
          <small>片段 {{ piece.seq }} · {{ Array.from(piece.content).length }} 字</small>
          <KnowledgePassage :content="piece.content" />
        </article>
      </div>
    </template>
    <template #footer v-if="selected?.chunkCount>15">
      <el-pagination background layout="prev,pager,next" :pager-count="5" :current-page="chunkPage" :page-size="15" :total="selected.chunkCount" @current-change="read" />
    </template>
  </el-drawer>
</template>
<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { Collection, FolderOpened, Plus, Upload } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import KnowledgePassage from './KnowledgePassage.vue'
import AiKnowledgeIndex from './AiKnowledgeIndex.vue'
import AiRag from './AiRag.vue'
import { api, confirm } from './api'

const rag=ref(null)
const url='/admin/knowledge'
const steps={QUEUED:'1/3 排队中',PARSING:'2/3 解析中',SPLITTING:'3/3 切片中'}
const bases=ref([]), current=ref(null), documents=ref([]), page=ref(1), total=ref(0)
const busy=ref(false), loading=ref(true), failed=ref(false), uploading=ref(false), picker=ref(null)
const form=ref({name:''}), editing=ref(false)
const selected=ref(null), showPreview=ref(false), reading=ref(false), pieces=ref([]), chunkPage=ref(1), pieceList=ref(null)
const size=n=>n<1024?`${n} B`:n<1048576?`${(n/1024).toFixed(1)} KB`:`${(n/1048576).toFixed(1)} MB`
let timer, revision=0, previewRevision=0, disposed=false

async function load(id=current.value?.id, number=page.value, background=false){
  if(disposed) return
  clearTimeout(timer)
  const version=++revision
  loading.value=!background
  try {
    const list=await api.get(url)
    if(version!==revision) return
    const base=list.find(b=>b.id===id) || list[0]
    const pageNo=base && base.id===id?Math.min(number,Math.max(1,Math.ceil(base.documentCount/15))):1
    const data=base?await api.get(`${url}/${base.id}/documents`,{params:{pageNo}}):{records:[],total:0}
    if(version!==revision) return
    failed.value=false
    bases.value=list
    current.value=base
    page.value=pageNo
    total.value=data.total
    documents.value=data.records
    if(list.some(b=>b.pending>0) || data.records.some(d=>steps[d.status])){
      timer=setTimeout(()=>load(base.id,pageNo,true),1500)
    }
  } catch {
    if(version===revision) failed.value=true
  } finally {
    if(version===revision) loading.value=false
  }
}
async function change(action,message,id=current.value?.id,number=page.value){
  if(busy.value || disposed) return
  busy.value=true
  clearTimeout(timer)
  revision++
  try {
    const result=await action()
    if(disposed) return
    ElMessage.success(message)
    await load(id==='new'?result:id,number)
  } catch { await load() }
  finally { busy.value=false }
}
function edit(base){
  form.value=base?{id:base.id,name:base.name,description:base.description,enabled:!!base.enabled}:{name:'',description:'',enabled:true}
  editing.value=true
}
function save(){
  const {id,name,description,enabled}=form.value
  if(!name.trim()) return
  const body={name:name.trim(),description:description.trim(),enabled}
  return change(async()=>{
    const saved=id?await api.put(`${url}/${id}`,body):await api.post(url,body)
    editing.value=false
    return saved
  },id?'已保存知识库':'已创建知识库，请上传文档',id||'new',id?page.value:1)
}
async function removeBase(base){
  if(await confirm(`删除「${base.name}」及其中的全部文档、原文件和片段？此操作无法撤销。`)){
    await change(()=>api.delete(`${url}/${base.id}`),'已删除知识库',null,1)
  }
}
async function upload(event){
  const file=event.target.files[0]
  event.target.value=''
  if(!file) return
  if(!/\.(pdf|docx?|txt|md|markdown)$/i.test(file.name)) return ElMessage.warning('请选择 PDF、Word、TXT 或 Markdown 文件')
  if(!file.size || file.size>3*1024*1024) return ElMessage.warning('文件不能为空，且不能超过 3 MB')
  const body=new FormData()
  body.append('file',file)
  const id=current.value.id
  uploading.value=true
  try { await change(()=>api.post(`${url}/${id}/documents`,body),'文档已上传，正在处理',id,1) }
  finally { uploading.value=false }
}
function toggle(doc,enabled){
  return change(()=>api.put(`${url}/documents/${doc.id}`,{enabled}),enabled?'文档已启用':'文档已停用')
}
async function resplit(doc){
  if(await confirm(`按标题和问答重新切分「${doc.filename}」？仅在本地处理。片段有变化时会移除这份文档的旧向量，需要手动重建索引。`)){
    await change(()=>api.post(`${url}/documents/${doc.id}/resplit`,{}),'已加入本地切片队列')
  }
}
function retry(doc){
  return change(()=>api.post(`${url}/documents/${doc.id}/retry`,{}),'已重新排队')
}
async function removeDoc(doc){
  if(await confirm(`删除「${doc.filename}」及其全部片段？此操作无法撤销。`)){
    await change(()=>api.delete(`${url}/documents/${doc.id}`),'已删除文档')
  }
}
function preview(doc){
  selected.value=doc
  showPreview.value=true
  return read(1)
}
async function read(pageNo){
  const version=++previewRevision
  chunkPage.value=pageNo
  reading.value=true
  pieces.value=[]
  pieceList.value?.closest('.el-drawer__body')?.scrollTo(0,0)
  try {
    const data=await api.get(`${url}/documents/${selected.value.id}/chunks`,{params:{pageNo}})
    if(version===previewRevision) pieces.value=data.records
  } catch { /* 保留重试入口 */ }
  finally { if(version===previewRevision) reading.value=false }
}
onMounted(()=>load())
onBeforeUnmount(()=>{ disposed=true; clearTimeout(timer); revision++; previewRevision++ })
</script>
<style scoped>
.knowledge { display:grid; grid-template-columns:clamp(235px,23%,310px) minmax(0,1fr); gap:18px; align-items:start }
.welcome { padding:clamp(38px,7vw,90px) 20px; text-align:center }
.book,.format { display:inline-grid; place-items:center; background:var(--tint); color:var(--accent); border-radius:12px }
.book { width:68px; height:68px; border-radius:20px; margin-bottom:20px }
.welcome p { color:var(--muted); line-height:1.9; margin:12px 0 22px }
.welcome small { display:block; margin-top:18px }
.bar,.actions,.title { display:flex; align-items:center; flex-wrap:wrap; gap:12px }
.bar { justify-content:space-between }
.actions .el-button { margin-left:0 }
.choices { display:grid; gap:6px; margin:16px -10px -8px; max-height:60vh; overflow:auto; padding:4px }
.choices button { display:flex; align-items:center; gap:10px; text-align:left; cursor:pointer; background:none; color:var(--ink); padding:14px 10px; border:none; border-radius:12px; font-size:14px }
.choices button:hover { background:var(--soft) }
.choices button[aria-pressed=true] { color:var(--accent); background:var(--tint) }
.choices span { flex:1; min-width:0 }
.choices>button>small { flex:none }
.choices b,.details b,h2 { overflow-wrap:anywhere }
.choices span small,.doc small { display:block; margin-top:5px }
.description,.limits { display:block; margin:10px 0 18px; color:var(--muted); line-height:1.7; white-space:pre-wrap; overflow-wrap:anywhere }
h3 small { margin-left:8px; font-weight:400 }
.documents { min-height:80px }
.doc { display:grid; grid-template-columns:40px minmax(0,1fr) 95px auto; align-items:center; gap:14px; padding:18px 0; border-top:1px solid var(--line) }
.doc:last-child { padding-bottom:0 }
.format { height:44px; font-weight:650; font-size:11px }
.error { color:var(--el-color-danger) }
.piece { padding:16px 18px; margin:14px 0; background:var(--soft); border-radius:12px }
.piece small { color:var(--accent); font-weight:600 }

@media(max-width:1120px){
  .knowledge { grid-template-columns:minmax(0,1fr) }
  .choices { grid-template-columns:repeat(auto-fit,minmax(min(200px,100%),1fr)); max-height:210px }
}
@media(max-width:760px){
  .doc { grid-template-columns:40px minmax(0,1fr) auto; gap:10px }
  .doc .actions { grid-column:2/-1; justify-content:flex-end }
  .format { align-self:start }
  .bar { gap:6px }
  h3 small { display:block; margin:4px 0 0 }
}
</style>

