<template>
  <el-drawer v-model="open" :title="entry.row?'编辑智能体草稿':'新建智能体'" size="min(620px,100%)"
             :before-close="close" :close-on-click-modal="false" @closed="emit('close')">
    <el-form label-position="top" :disabled="saving" @submit.prevent>
      <div class="basic">
        <el-form-item label="角色头像">
          <div class="avatars"><button type="button" v-for="(icon,key) in avatars" :key="key" :aria-pressed="form.avatar===key"
            :disabled="saving" @click="form.avatar=key">{{ icon }}</button></div>
        </el-form-item>
        <el-form-item label="名称" required><el-input v-model="form.name" maxlength="40" placeholder="例如：小优 · 智能导购" /></el-form-item>
      </div>
      <el-form-item label="角色描述"><el-input v-model="form.description" maxlength="200" placeholder="用一句话描述这个角色解决的问题" /></el-form-item>
      <el-form-item label="角色提示词" required>
        <el-input v-model="form.prompt" type="textarea" :rows="5" maxlength="4000" show-word-limit placeholder="写明职责、工作方式和不能做的事。不要填写密钥或个人信息。" />
      </el-form-item>
      <h3>模型与知识</h3>
      <el-form-item label="对话模型">
        <el-select v-model="form.modelRef" clearable :value-on-clear="null" placeholder="可暂存草稿，发布前必须选择">
          <el-option v-if="staleModel" :value="form.modelRef" :label="modelLabel(center,form.modelRef)" disabled />
          <el-option v-for="m in center.models" :key="m.ref" :value="m.ref" :label="modelLabel(center,m.ref)" />
        </el-select>
        <small v-if="!center.models.length">请先在「模型管理」中启用对话模型。</small>
      </el-form-item>
      <el-form-item label="知识库（可选）">
        <el-select v-model="form.indexId" clearable :value-on-clear="null" placeholder="不绑定知识库">
          <el-option v-if="staleIndex" :value="form.indexId" :label="knowledgeLabel(center,form.indexId)" disabled />
          <el-option v-if="center.knowledge" :value="center.knowledge.indexId" :label="knowledgeLabel(center,center.knowledge.indexId)" />
        </el-select>
        <small>仅可绑定已公开的知识索引。索引重建后需要重新选择并发布。</small>
      </el-form-item>
      <el-alert v-if="staleModel || staleIndex" type="warning" :closable="false" title="原绑定已失效，请重新选择或清除后再保存。" />
      <h3>工具权限</h3>
      <el-checkbox-group v-model="form.tools" class="tool-grid">
        <el-checkbox v-for="tool in center.tools" :key="tool.key" :value="tool.key" border>
          {{ tool.label }}<small>{{ tool.description }}</small>
        </el-checkbox>
      </el-checkbox-group>
      <small>工具均为只读。优惠券和试算使用当前登录账号，不可指定其他买家。</small>
      <h3>执行上限</h3>
      <div class="limits">
        <el-form-item v-for="field in limits" :key="field.key" :label="field.label">
          <el-input-number v-model="form[field.key]" :min="1" :max="field.max" :precision="0" controls-position="right" />
        </el-form-item>
      </div>
      <small>每次导购分别限制工具调用次数、各轮累计输出 Token 和总时长。后台调试只运行单个工具。开放给买家需授权商品搜索和结算试算。</small>
    </el-form>
    <template #footer>
      <div class="buttons">
        <el-button :disabled="saving" @click="close()">取消</el-button>
        <el-button :disabled="saving || !valid || !form.modelRef" @click="debug=true">调试草稿</el-button>
        <el-button type="primary" :loading="saving" :disabled="!valid || (!!entry.row && !dirty)" @click="save">保存草稿</el-button>
      </div>
    </template>
    <AgentDebug v-if="debug" :center="center" :draft="form" @close="debug=false" />
  </el-drawer>
</template>
<script setup>
import {computed, ref} from 'vue'
import {onBeforeRouteLeave, onBeforeRouteUpdate} from 'vue-router'
import {ElMessage} from 'element-plus'
import {api,confirm} from '../api'
import {avatars, url, modelLabel, knowledgeLabel} from './agent'
import AgentDebug from './AgentDebug.vue'

const props=defineProps({entry:Object,center:Object})
const emit=defineEmits(['close','saved'])
const open=ref(true), saving=ref(false), debug=ref(false)
const initial=JSON.stringify(props.entry.config)
const form=ref(JSON.parse(initial))
const limits=[{label:'最大步数',key:'maxSteps',max:12},{label:'输出 Token 上限',key:'maxTokens',max:32768},{label:'超时（秒）',key:'timeoutSeconds',max:60}]
const dirty=computed(()=>JSON.stringify(form.value)!==initial)
const staleModel=computed(()=>form.value.modelRef && !props.center.models.some(m=>m.ref===form.value.modelRef))
const staleIndex=computed(()=>form.value.indexId && props.center.knowledge?.indexId!==form.value.indexId)
const valid=computed(()=>form.value.name.trim() && form.value.prompt.trim() && !staleModel.value && !staleIndex.value && limits.every(l=>form.value[l.key]>0))
function allowClose(){ return !saving.value && (!dirty.value || confirm('放弃尚未保存的修改？')) }
onBeforeRouteLeave(allowClose)
onBeforeRouteUpdate(allowClose)
async function close(){ if (await allowClose()) open.value=false }
async function save(){
  if (saving.value || !valid.value) return
  saving.value=true
  try {
    const row=props.entry.row
    const config={...form.value,name:form.value.name.trim(),prompt:form.value.prompt.trim()}
    if (row) await api.put(`${url}/${row.id}`,{config,revision:row.revision})
    else await api.post(url,config)
    ElMessage.success('草稿已保存，未改变发布版本')
    emit('saved')
  } catch { /* 保留输入，供用户核对或复制 */ } finally { saving.value=false }
}
</script>
<style scoped>
.tool-grid { display:grid; grid-template-columns:repeat(auto-fit,minmax(min(100%,220px),1fr)); gap:10px }
.tool-grid .el-checkbox { margin:0; height:auto; padding:12px; align-items:baseline; white-space:normal; border-radius:10px }
.tool-grid .is-checked { background:var(--tint) }
.basic,.limits { display:grid; gap:12px; grid-template-columns:auto 1fr }
.avatars,.buttons { display:flex; gap:6px; flex-wrap:wrap }
.buttons { justify-content:flex-end }
.buttons .el-button { margin:0; min-width:0 }
.avatars button { border:1px solid var(--line); border-radius:9px; width:36px; height:32px; background:white; cursor:pointer; font-size:17px }
.avatars button[aria-pressed=true] { background:var(--tint); border-color:var(--accent) }
h3 { border-top:1px solid var(--line); padding-top:20px; font-size:15px; margin:22px 0 12px }
small { display:block; font-size:12px; line-height:1.65; margin-top:6px; color:var(--muted) }
.limits { grid-template-columns:repeat(3,minmax(0,1fr)) }
.limits .el-form-item { margin-bottom:4px }
.el-input-number { width:100% }
@media(max-width:480px){.basic,.limits { grid-template-columns:1fr; gap:0 }}
</style>
