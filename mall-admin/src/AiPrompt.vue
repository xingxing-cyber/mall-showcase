<template>
  <el-skeleton v-if="loading" :rows="6" animated />
  <el-empty v-else-if="!data" description="提示词加载失败"><el-button @click="load">重试</el-button></el-empty>
  <div v-else class="prompt-grid">
    <section class="panel editor">
      <div class="heading"><h2>客服人设与回答风格</h2><el-tag>{{ current ? `生效中 · V${current.id}` : '内置默认' }}</el-tag></div>
      <p>写明客服身份、回答方式和推荐偏好。每次对话都会发送给模型，请勿填写密钥或个人信息。</p>
      <el-input v-model="draft" type="textarea" aria-label="客服提示词" :rows="11" :disabled="saving" maxlength="4000" show-word-limit />
      <div class="guard">固定规则：仅回答购物问题，推荐商品时先查询实时信息，不索取密码，不代用户操作订单。发布不会移除这些规则。</div>
      <div class="buttons">
        <el-button type="primary" :loading="saving" :disabled="!dirty || !draft.trim()" @click="publish">发布并生效</el-button>
        <el-button :disabled="saving || !dirty" @click="draft=active">撤销编辑</el-button>
        <el-button :disabled="saving" link @click="use(data.original)">载入内置默认</el-button>
      </div>
    </section>
    <section class="panel">
      <h2>历史版本</h2><p>最近 20 次发布。载入后可编辑，再次发布才会替换现有版本。</p>
      <div class="versions">
        <div v-for="v in data.versions" :key="v.id" class="version">
          <div class="heading"><b>V{{ v.id }} · {{ v.created.replace('T',' ').slice(0,16) }}</b>
            <el-button link type="primary" :disabled="saving" @click="use(v.content)">载入</el-button></div>
          <small>{{ v.content }}</small>
        </div>
        <el-empty v-if="!current" description="发布后会在这里保留版本" :image-size="74" />
      </div>
    </section>
  </div>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api, confirm } from './api'
const url='/admin/ai-settings/prompt'
const loading=ref(true),saving=ref(false),data=ref(null),draft=ref('')
const current=computed(()=>data.value?.versions[0])
const active=computed(()=>current.value?.content ?? data.value?.original ?? '')
const dirty=computed(()=>draft.value.trim()!==active.value)
async function load(){
  loading.value=true
  try { data.value=await api.get(url);draft.value=active.value }
  catch { /* 保留重试入口 */ } finally { loading.value=false }
}
async function use(content){
  if (!dirty.value || await confirm('覆盖尚未发布的编辑内容？')) draft.value=content
}
async function publish(){
  if (saving.value || !await confirm('发布后，下一条外部模型问答将使用新提示词。确认发布？')) return
  saving.value=true
  try {
    data.value=await api.put(url,{content:draft.value.trim(),version:current.value?.id ?? 0})
    draft.value=active.value
    ElMessage.success('新版本已生效')
  } catch { /* 保留草稿 */ } finally { saving.value=false }
}
onMounted(load)
</script>
<style scoped>
.prompt-grid { display:grid; grid-template-columns:minmax(0,1.7fr) minmax(300px,1fr); gap:18px; align-items:start }
.heading,.buttons { display:flex; align-items:center; flex-wrap:wrap; gap:10px }
.heading { justify-content:space-between }
p,.guard { color:var(--muted); line-height:1.7; margin:12px 0 20px }
.editor :deep(textarea) { padding:16px 16px 28px; font:inherit; line-height:1.8 }
.guard { background:var(--soft); padding:12px 16px; border-radius:12px; font-size:13px }
.buttons .el-button { margin-left:0 }
.versions { max-height:410px; overflow:auto; padding-right:6px }
.version { border-top:1px solid var(--line); padding:14px 0 }
.version small { display:block; white-space:pre-wrap; overflow-wrap:anywhere; margin-top:8px; line-height:1.65; max-height:125px; overflow:auto }
@media(max-width:1050px){.prompt-grid { grid-template-columns:minmax(0,1fr) }}
</style>
