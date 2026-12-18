<template>
  <el-button link :disabled="busy || !base?.enabled || running" @click="open">本地评测</el-button>
  <el-drawer v-model="visible" title="检索评测 · 商城售后" size="min(620px,100vw)" destroy-on-close>
    <div class="line">
      <h3>{{ target?.name }}</h3>
      <el-button type="primary" plain :loading="running" @click="evaluate">{{ report?'重新评测':'开始评测' }}</el-button>
    </div>
    <p>用《商城客服知识库.md》的 7 个固定问题测试当前选中库。只检索已启用且解析完成的文档，不调用模型，也不会更改发布设置。</p>
    <p class="note">对比旧版单轮补词与新版多轮重排，两组均使用本地关键词检索，最多引用 3 条。覆盖预期要点且不夹带无关片段才算通过。此结果不代表线上向量检索或回答准确率。</p>
    <p v-if="error" class="error">{{ error }}</p>
    <el-skeleton v-else-if="running" :rows="5" animated />
    <template v-else-if="report">
      <div class="summary">
        <div v-for="mode in modes" :key="mode.id">
          <small>{{ mode.name }}通过</small>
          <strong>{{ count(mode.id) }} <span>/ {{ report.cases.length }}</span></strong>
        </div>
      </div>
      <small>共检索 {{ report.passages }} 个片段 · 编号按「文档 ID / 片段」显示</small>
      <article v-for="(item,i) in report.cases" :key="item.question">
        <div class="line"><b>{{ i+1 }}. {{ item.question }}</b>
          <el-tag :type="item.after.passed?'success':'warning'" size="small">{{ item.after.passed?'通过':'需核对' }}</el-tag>
        </div>
        <p>预期：{{ item.expected }}</p>
        <div v-for="mode in modes" :key="mode.id" class="result">
          <small>{{ mode.name }}</small>
          <span>{{ item[mode.id].sources.join('、') || '无引用' }}</span>
          <small>{{ item[mode.id].passed?'通过':'需核对' }}</small>
        </div>
      </article>
      <p>采用样例文档的关键短语自动判定。若本库使用其他措辞或有自己的价保政策，请按实际规则核对。</p>
    </template>
  </el-drawer>
</template>
<script setup>
import { ref } from 'vue'
import { api } from './api'
const props=defineProps({base:Object,busy:Boolean})
const visible=ref(false), running=ref(false), target=ref(null), report=ref(null), error=ref('')
const modes=[{id:'before',name:'优化前'},{id:'after',name:'优化后'}]
const count=id=>report.value.cases.filter(row=>row[id].passed).length
function open(){
  target.value=props.base
  visible.value=true
  error.value=''
  report.value=null
}
async function evaluate(){
  if(running.value || !target.value) return
  running.value=true
  error.value=''
  report.value=null
  try { report.value=await api.post(`/admin/knowledge/rag/evaluate/${target.value.id}`,{},{silent:true,timeout:60000}) }
  catch(e){ error.value=e.message || '评测未完成，请稍后重试。' }
  finally { running.value=false }
}
</script>
<style scoped>
.line,.result { display:flex; align-items:center; justify-content:space-between; gap:10px; flex-wrap:wrap }
h3,b,.result span { overflow-wrap:anywhere }
p,small,.result { font-size:13px; line-height:1.75; color:var(--muted) }
p { margin:10px 0 16px }
.note,.summary>div { padding:12px 16px; background:var(--soft); border-radius:12px }
.summary { display:grid; grid-template-columns:1fr 1fr; gap:12px; margin:22px 0 14px }
.summary>div:last-child { background:var(--tint); color:var(--accent) }
strong { display:block; font-size:26px; margin-top:4px }
strong span { font-size:14px; font-weight:500 }
article { margin-top:16px; padding-top:16px; border-top:1px solid var(--line) }
article p { margin:5px 0 8px }
.result span { flex:1; color:var(--ink) }
.error { color:var(--el-color-danger) }
</style>
