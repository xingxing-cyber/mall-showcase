<template>
  <el-dialog v-model="open" append-to-body width="min(800px,95vw)" :title="draft?'调试草稿':`调试发布版本 V${row.published}`" @closed="emit('close')">
    <el-skeleton v-if="loading" :rows="3" animated />
    <el-button v-else-if="!result" @click="check">重新检查</el-button>
    <template v-else>
      <details class="snapshot"><summary>配置检查通过 · {{ result.config.name }} · 查看快照</summary>
        <AgentSnapshot :config="result.config" :center="center" />
      </details>
      <ToolRunner v-if="allowed.length" :tools="allowed" :draft="draft" :row="row" />
      <p v-else>未授权工具，仅检查了配置引用，未连接模型。</p>
    </template>
  </el-dialog>
</template>
<script setup>
import {computed,ref,onMounted} from 'vue'
import {api} from '../api'
import {url} from './agent'
import AgentSnapshot from './AgentSnapshot.vue'
import ToolRunner from './ToolRunner.vue'
const props=defineProps({row:Object,draft:Object,center:Object})
const emit=defineEmits(['close'])
const open=ref(true),result=ref(null),loading=ref(false)
const allowed=computed(()=>props.center.tools.filter(t=>result.value.config.tools.includes(t.key)))
async function check(){
  loading.value=true
  try {
    result.value=props.draft ? await api.post(`${url}/preview`,{config:props.draft}) :
      await api.post(`${url}/${props.row.id}/debug`,{version:props.row.published})
  } catch { result.value=null } finally { loading.value=false }
}
onMounted(check)
</script>
<style scoped>
.snapshot { margin-bottom:16px }
summary { cursor:pointer; color:var(--accent); line-height:1.8; overflow-wrap:anywhere; margin-bottom:10px }
</style>
