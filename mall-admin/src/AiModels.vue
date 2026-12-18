<template>
  <el-skeleton v-if="!catalog && busy" :rows="6" animated />
  <el-empty v-else-if="!catalog" description="模型加载失败"><el-button @click="load">重试</el-button></el-empty>
  <template v-else>
    <section class="panel routing">
      <div class="heading">
        <h2>客服模型</h2>
        <el-tag :type="current.enabled?'success':'info'">{{ current.enabled?'对话已启用':'对话已停用' }}</el-tag>
      </div>
      <p>默认模型还未输出文字就失败时，最多切换一次备用模型。停用默认模型会暂停外部问答，不影响本地查单。</p>
      <div class="route-form">
        <label>默认对话模型
          <el-select v-model="selection.primaryId" @change="clearConflict">
            <el-option v-for="p in chats" :key="p.id" :value="p.id" :label="caption(p)" :disabled="!p.enabled" />
          </el-select>
        </label>
        <label>备用对话模型
          <el-select v-model="selection.backupId" clearable placeholder="不使用备用模型">
            <el-option v-for="p in chats" :key="p.id" :value="p.id" :label="caption(p)" :disabled="!p.enabled || selection.primaryId===p.id" />
          </el-select>
        </label>
        <el-button type="primary" :disabled="!!busy || !dirty" @click="apply">保存选择</el-button>
      </div>
    </section>
    <section class="panel">
      <div class="heading"><h2>已配置模型 · {{ catalog.profiles.length }}</h2>
        <el-button type="primary" :icon="Plus" :disabled="!!busy" @click="edit()">新增模型</el-button>
      </div>
      <p>新增后不会自动替换客服模型。向量模型用于知识库索引和检索测试，不参与客服对话。</p>
      <article v-for="p in catalog.profiles" :key="p.id" class="model">
        <div class="info">
          <div class="tags">
            <b>{{ p.label }}</b><small>#{{ p.id }}</small>
            <el-tag v-if="p.id===current.id" size="small">默认</el-tag>
            <el-tag v-if="p.id===catalog.routing.backupId" type="warning" size="small">备用</el-tag>
            <el-tag v-if="!p.managed" type="info" size="small">启动配置</el-tag>
            <span class="status" :class="p.enabled?'good':''">{{ p.enabled?'已启用':'已停用' }}</span>
          </div>
          <div class="meta">{{ p.kind==='CHAT'?'对话':'向量' }} · {{ p.model || '未填写模型 ID' }} · {{ p.timeoutSeconds }} 秒超时</div>
          <small>{{ p.endpoint || '尚未配置服务地址' }}</small>
        </div>
        <div class="actions">
          <el-button type="primary" link :loading="busy==='test'+p.id" :disabled="!!busy || !p.enabled" @click="test(p)">测试连接</el-button>
          <el-button link :disabled="!!busy" @click="edit(p)">编辑</el-button>
          <el-button v-if="p.id===1 && p.managed" link :disabled="!!busy" @click="restore">恢复启动配置</el-button>
          <el-button v-if="p.id!==1 && p.id!==current.id && p.id!==catalog.routing.backupId" type="danger" link :disabled="!!busy" @click="remove(p)">删除</el-button>
        </div>
      </article>
    </section>
  </template>
  <el-dialog v-model="visible" class="ai-model-editor" top="4vh" :title="form.id?'编辑模型':'新增模型'" width="min(620px,94vw)" :close-on-click-modal="false" :before-close="closeEditor" @closed="form.apiKey=''" destroy-on-close>
    <el-form label-position="top" @submit.prevent="save">
      <div class="two">
        <el-form-item label="显示名称"><el-input v-model.trim="form.label" maxlength="48" placeholder="例如：导购助手" /></el-form-item>
        <el-form-item label="模型类型"><el-select v-model="form.kind" :disabled="!!form.id">
          <el-option value="CHAT" label="对话 · Chat" /><el-option value="EMBEDDING" label="向量 · Embedding" />
        </el-select></el-form-item>
      </div>
      <el-form-item label="服务地址"><el-input v-model.trim="form.endpoint" placeholder="https://服务商域名" maxlength="512" />
        <small>新增地址须使用公网 HTTPS。对话模型需支持流式输出和工具调用。</small>
      </el-form-item>
      <el-form-item label="模型 ID"><el-input v-model.trim="form.model" placeholder="填写服务商提供的模型 ID" maxlength="128" /></el-form-item>
      <el-form-item label="API Key"><el-input v-model.trim="form.apiKey" type="password" autocomplete="new-password" maxlength="4096" :placeholder="form.hasKey?'已配置，同地址留空保留原密钥':'请输入服务密钥'" /></el-form-item>
      <div class="two">
        <template v-if="form.kind==='CHAT'">
          <el-form-item label="随机程度 · Temperature"><el-input-number v-model="form.temperature" :min="0" :max="2" :step="0.1" :precision="2" /></el-form-item>
          <el-form-item label="最大输出 Token"><el-input-number v-model="form.maxTokens" :min="1" :max="32768" :step="128" :precision="0" /></el-form-item>
        </template>
        <el-form-item label="请求超时（秒）"><el-input-number v-model="form.timeoutSeconds" :min="1" :max="60" :precision="0" /></el-form-item>
        <el-form-item label="模型状态"><el-switch v-model="form.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
      </div>
      <div class="two rates">
        <el-form-item label="输入单价（元 / 百万 Token）"><el-input-number v-model="form.inputRate" :min="0" :max="999999" :controls="false" :precision="6" placeholder="不估算" /></el-form-item>
        <el-form-item v-if="form.kind==='CHAT'" label="输出单价（元 / 百万 Token）"><el-input-number v-model="form.outputRate" :min="0" :max="999999" :controls="false" :precision="6" placeholder="不估算" /></el-form-item>
      </div>
      <small>按服务商报价填写，留空不估算。请在更换模型时核对单价，历史费用不会重算。</small>
    </el-form>
    <template #footer>
      <el-button :disabled="!!busy" @click="visible=false">取消</el-button>
      <el-button type="primary" :loading="busy==='save'" @click="save">保存模型</el-button>
    </template>
  </el-dialog>
</template>
<script setup>
import { computed,onMounted,ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { api,confirm } from './api'
const base='/admin/ai-settings',url=base+'/models'
const catalog=ref(null),selection=ref({}),form=ref({}),visible=ref(false),busy=ref('')
const chats=computed(()=>catalog.value.profiles.filter(p=>p.kind==='CHAT'))
const current=computed(()=>chats.value.find(p=>p.id===catalog.value.routing.primaryId))
const dirty=computed(()=>selection.value.primaryId!==catalog.value.routing.primaryId || (selection.value.backupId??null)!==(catalog.value.routing.backupId??null))
const caption=p=>`${p.label} #${p.id}${p.enabled?'':'（停用）'}`
const clearConflict=()=>{ if(selection.value.primaryId===selection.value.backupId) selection.value.backupId=null }
function closeEditor(done){ if(!busy.value) done() }
async function run(action,request,message){
  if (busy.value) return
  busy.value=action
  try {
    const result=await request()
    if (result?.profiles) {
      catalog.value=result
      selection.value={...result.routing}
    }
    if (action==='save') visible.value=false
    if (message) ElMessage.success(message)
  } catch { /* 请求层统一提示 */ } finally { busy.value='' }
}
function load(){ return run('load',()=>api.get(url)) }
function edit(p){
  form.value=p?{...p,apiKey:''}:{label:'',kind:'CHAT',model:'',endpoint:'',apiKey:'',enabled:true,temperature:0.7,maxTokens:1024,timeoutSeconds:60,inputRate:null,outputRate:null}
  visible.value=true
}
async function save(){
  const p=form.value
  if (!p.label || !p.model || !p.endpoint || (!p.hasKey && !p.apiKey)) return ElMessage.warning('请填写名称、模型 ID、地址和密钥')
  if (p.timeoutSeconds==null || (p.kind==='CHAT' && (p.temperature==null || p.maxTokens==null))) return ElMessage.warning('请填写完整的请求参数')
  if (p.kind==='CHAT' && (p.inputRate==null)!==(p.outputRate==null)) return ElMessage.warning('输入和输出单价请同时填写，或同时留空')
  if (p.id && [current.value.id,catalog.value.routing.backupId].includes(p.id)) {
    const message=p.enabled?'该模型正在使用。保存后顾客咨询及上下文可能发送给该服务商并产生费用。确认保存？':p.id===current.value.id?'停用默认模型将暂停外部问答，确认继续？':'停用后会取消备用设置，确认继续？'
    if (!await confirm(message)) return
  }
  const {id,managed,hasKey,...input}=p
  if (p.kind==='EMBEDDING') Object.assign(input,{temperature:0.7,maxTokens:1024,outputRate:null})
  return run('save',()=>id?api.put(`${url}/${id}`,input):api.post(url,input),'模型已保存')
}
async function apply(){
  if (!await confirm('顾客咨询、最近对话和商品信息将发送给所选服务商，包括故障时的备用服务，可能产生费用。确认保存？')) return
  return run('apply',()=>api.put(base+'/routing',selection.value),'模型选择已生效')
}
async function test(p){
  if (!await confirm(`向「${p.label}」发送一条简短测试请求，可能产生费用。确认测试？`)) return
  return run('test'+p.id,()=>api.post(`${url}/${p.id}/test`,{}),p.kind==='CHAT'?'已收到流式回复':'已收到向量数据')
}
async function remove(p){
  if (await confirm(`删除「${p.label}」及其密钥？历史统计会保留。`)) return run('remove',()=>api.delete(`${url}/${p.id}`),'模型已删除')
}
async function restore(){
  if (!await confirm('清除 1 号模型的后台配置和密钥，恢复部署配置并设为默认，同时取消备用选择。其他模型仍保留。确认继续？')) return
  return run('restore',async()=>{await api.delete(base);return api.get(url)},'已恢复启动配置')
}
onMounted(load)
</script>
<style scoped>
:global(.el-dialog.ai-model-editor) { display:flex; flex-direction:column; max-height:92dvh; margin-bottom:4vh }
:global(.ai-model-editor .el-dialog__body) { overflow-y:auto; padding-right:6px; min-height:0 }
:global(.ai-model-editor .el-dialog__footer) { flex:none; border-top:1px solid var(--line); margin-top:14px }
.routing { margin-bottom:18px }
.heading,.tags,.actions { display:flex; align-items:center; flex-wrap:wrap; gap:10px }
.heading { justify-content:space-between }
p,.meta,small { color:var(--muted); line-height:1.65 }
p { margin:10px 0 18px }
.route-form,.two { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)) auto; gap:14px; align-items:end }
.route-form .el-select { margin-top:8px }
.model { display:flex; justify-content:space-between; align-items:center; gap:18px; padding:20px 0; border-top:1px solid var(--line) }
.model:last-child { padding-bottom:0 }
.info { min-width:0; overflow-wrap:anywhere }
.meta { margin-top:6px }
.actions { flex-shrink:0; gap:18px }
.actions .el-button { margin-left:0 }
.two { grid-template-columns:repeat(2,minmax(0,1fr)); row-gap:0 }
.two .el-input-number { width:100% }
.rates .el-form-item { margin-bottom:6px }
@media(max-width:760px){.route-form {grid-template-columns:1fr}.model{align-items:start;flex-direction:column;gap:8px}}
@media(max-width:480px){.two { grid-template-columns:1fr }}
</style>

