<template>
  <el-skeleton v-if="loading" :rows="5" animated />
  <el-empty v-else-if="!center" description="无法加载智能体"><el-button @click="load">重试</el-button></el-empty>
  <template v-else>
    <header class="bar">
      <div><h2>智能体管理 <small>{{ center.agents.length }}</small></h2>
        <p>启用后可在后台调试。单独开放的版本才会出现在买家端，普通客服仍是默认选项。</p></div>
      <div class="actions">
        <el-button :icon="Refresh" circle aria-label="刷新智能体" :disabled="busy" @click="load" />
        <el-button :disabled="busy" @click="workbench=true">工具中心 · {{ center.tools.length }}</el-button>
        <el-button type="primary" :icon="Plus" :disabled="busy" @click="edit()">新建智能体</el-button>
      </div>
    </header>
    <div v-if="!center.agents.length" class="starter panel">
      <div class="intro"><span>快速开始</span><h2>选择第一个角色</h2><p>模板只会填充草稿，你可以先修改，再决定是否保存。</p></div>
      <button v-for="key in ['shop','support']" :key="key" @click="edit(null,key)">
        <i>{{ avatars[key] }}</i><strong>{{ newDraft(center,key).name }}</strong>
        <p>{{ newDraft(center,key).description }}</p><b>使用模板 →</b>
      </button>
    </div>
    <div v-else class="grid" v-loading="busy">
      <article v-for="row in center.agents" :key="row.id" class="panel card">
        <div class="identity">
          <i>{{ avatars[row.draft.avatar] }}</i>
          <div><h3>{{ row.draft.name }}</h3><small>{{ row.published ? `已发布 V${row.published}` : '尚未发布' }}{{ row.changed && row.published ? ' · 草稿有改动' : '' }}</small></div>
          <el-tag :type="status(row).type" round>{{ status(row).label }}</el-tag>
        </div>
        <p>{{ row.draft.description || '暂无角色描述' }}</p>
        <b v-if="row.exposed">V{{ row.published }} · {{ row.problems.length ? '导购暂不可用' : '已开放给买家' }}</b>
        <dl>
          <dt>草稿模型</dt><dd>{{ modelLabel(center,row.draft.modelRef) }}</dd>
          <dt>知识库</dt><dd>{{ knowledgeLabel(center,row.draft.indexId) }}</dd>
          <dt>工具权限</dt><dd>{{ row.draft.tools.length ? row.draft.tools.map(key=>center.tools.find(t=>t.key===key)?.label || key).join('、') : '未授权工具' }}</dd>
        </dl>
        <p v-if="row.publishedName && row.publishedName!==row.draft.name">发布名称：{{ row.publishedName }}</p>
        <p v-if="row.problems.length" class="issue">V{{ row.published }}：{{ row.problems.join('；') }}</p>
        <footer class="actions">
          <el-button type="primary" plain size="small" @click="edit(row)">编辑草稿</el-button>
          <el-button v-if="row.changed" link type="primary" @click="publish(row)">发布</el-button>
          <el-button v-if="row.published" link @click="history=row">版本</el-button>
          <router-link v-if="row.published" :to="{path:'/ai',query:{tab:'executions',agent:row.id}}">执行追踪</router-link>
          <el-button v-if="row.enabled" link :disabled="!!row.problems.length" @click="debug=row">调试</el-button>
          <el-button v-if="row.enabled" link :type="row.exposed?'warning':'primary'" :disabled="!row.exposed && !!row.problems.length" @click="storefront(row)">{{ row.exposed?'撤下导购':'开放给买家' }}</el-button>
          <el-button v-if="row.published" link :disabled="!row.enabled && !!row.problems.length" @click="toggle(row)">{{ row.enabled?'停用':'启用' }}</el-button>
          <el-button v-if="!row.enabled" link type="danger" @click="remove(row)">删除</el-button>
        </footer>
      </article>
    </div>
    <el-drawer v-model="workbench" title="工具中心 · 独立调试" size="min(840px,100%)" destroy-on-close>
      <ToolRunner :tools="center.tools" />
    </el-drawer>
    <AgentEditor v-if="editor" :center="center" :entry="editor" @close="editor=null" @saved="editor=null;load()" />
    <AgentHistory v-if="history" :row="history" :center="center" :busy="busy" @close="history=null" @rollback="rollback" />
    <AgentDebug v-if="debug" :row="debug" :center="center" @close="debug=null" />
  </template>
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { api, confirm } from '../api'
import { avatars, url, newDraft, modelLabel, knowledgeLabel, status } from './agent'
import ToolRunner from './ToolRunner.vue'
import AgentEditor from './AgentEditor.vue'
import AgentDebug from './AgentDebug.vue'
import AgentHistory from './AgentHistory.vue'

const center=ref(null), loading=ref(true), busy=ref(false)
const workbench=ref(false)
const editor=ref(null), history=ref(null), debug=ref(null)
async function load(){
  loading.value=true
  try { center.value=await api.get(url) }
  catch { center.value=null } finally { loading.value=false }
}
function edit(row=null, template='') {
  editor.value={row,config:row?.draft || newDraft(center.value,template)}
}
async function change(text, request, done) {
  if (busy.value || !await confirm(text)) return
  busy.value=true
  try {
    await request()
    history.value=null
    ElMessage.success(done)
    await load()
  } catch { /* 请求层显示错误，保留当前界面 */ } finally { busy.value=false }
}
function publish(row) {
  const note=row.enabled?'启用中的版本会切换到新配置，买家导购需重新开放。':'发布后需手动启用才能调试该版本。'
  change(`将「${row.draft.name}」的草稿发布为 V${row.published+1}？${note}`,
    ()=>api.post(`${url}/${row.id}/publish`,{revision:row.revision}), '已发布新版本')
}
function storefront(row) {
  const info=row.exposed?'撤下后买家将无法再使用该版本。':'买家可主动选择这个版本。问题和必要的商品、优惠、试算数据将发送给绑定的模型，可能产生调用费用。'
  change(`${row.exposed?'撤下':'开放'}「${row.publishedName}」V${row.published}？${info}`,
    ()=>api.put(`${url}/${row.id}/storefront`,{revision:row.revision,enabled:!row.exposed}),row.exposed?'已撤下导购':'已开放给买家')
}
function toggle(row) {
  const label=row.enabled?'停用':'启用'
  change(`确认${label}「${row.publishedName}」V${row.published}？${row.exposed?'买家导购将同时撤下。':'开放给买家需要单独确认。'}`,
    ()=>api.put(`${url}/${row.id}/enabled`,{revision:row.revision,enabled:!row.enabled}),`已${label}`)
}
function remove(row) {
  change(`删除「${row.draft.name}」？删除后将不能再从管理中心访问草稿和历史版本。`,
    ()=>api.delete(`${url}/${row.id}`,{params:{revision:row.revision}}),'已删除智能体')
}
function rollback(version) {
  const row=history.value
  change(`用 V${version} 的配置发布 V${row.published+1}？当前草稿会保留，启停状态不变，买家导购需重新开放。`,
    ()=>api.post(`${url}/${row.id}/rollback/${version}`,{revision:row.revision}),'已回滚并生成新版本')
}
onMounted(load)
</script>
<style scoped>
.bar,.actions,.identity { display:flex; align-items:center; gap:12px }
.bar,.actions { flex-wrap:wrap }
.bar { margin:24px 0 20px; justify-content:space-between }
.actions .el-button { margin:0 }
.actions a { font-size:14px; color:var(--accent) }
small,p,dt { font-size:13px; color:var(--muted); font-weight:400; line-height:1.65 }
p { margin:6px 0 0; overflow-wrap:anywhere }
h2 small { background:var(--tint); padding:2px 9px; border-radius:20px; color:var(--accent) }
.grid,.starter { display:grid; gap:18px; grid-template-columns:repeat(auto-fit,minmax(min(100%,330px),1fr)) }
.starter { padding:clamp(20px,3.2vw,48px); grid-template-columns:repeat(3,minmax(0,1fr)); background:linear-gradient(125deg,var(--tint),white 65%) }
.intro { align-self:center; padding-right:10px }
.intro span,b { font-size:13px; color:var(--accent) }
.intro h2 { margin:12px 0; font-size:23px }
.starter button { display:grid; text-align:left; background:white; border:1px solid var(--line); border-radius:16px; padding:22px; color:var(--ink); cursor:pointer; transition:box-shadow .2s,border-color .2s }
.starter button:hover { border-color:var(--accent); box-shadow:0 8px 24px #243c6810 }
strong { font-size:16px; margin-top:18px }
b { align-self:end; margin-top:22px }
i { display:grid; place-items:center; width:46px; height:46px; border-radius:14px; background:var(--tint); font-size:24px; font-style:normal; flex:none }
.card { display:flex; flex-direction:column; gap:10px }
h3 { font-size:16px; overflow-wrap:anywhere; margin-bottom:3px }
.identity .el-tag { margin-left:auto; flex:none }
dl { display:grid; grid-template-columns:65px 1fr; gap:8px; background:var(--soft); padding:14px; border-radius:12px; font-size:13px; line-height:1.65; margin:4px 0 12px }
dd { overflow-wrap:anywhere }
footer { margin-top:auto; border-top:1px solid var(--line); padding-top:16px }
.issue { color:var(--el-color-danger) }
@media(max-width:1000px){.starter { grid-template-columns:1fr 1fr }.intro { grid-column:1/-1 }}
@media(max-width:620px){.starter { grid-template-columns:1fr }}
</style>
