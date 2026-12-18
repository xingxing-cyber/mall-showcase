<template>
  <el-drawer v-model="open" title="发布历史" size="min(530px,100%)" @closed="emit('close')">
    <p>回滚会生成新版本，不覆盖草稿。旧版本的模型或知识索引失效时，不能直接回滚。</p>
    <section v-for="v in versions" :key="v.version">
      <header>
        <b>V{{ v.version }} <small v-if="v.restoredFrom">来自 V{{ v.restoredFrom }}</small></b>
        <small>{{ v.created.replace('T',' ').slice(0,16) }}</small>
        <el-tag v-if="v.version===row.published" size="small">当前发布</el-tag>
        <el-button v-else link type="primary" :disabled="busy" @click="emit('rollback',v.version)">回滚至此</el-button>
      </header>
      <AgentSnapshot :config="v.config" :center="center" />
    </section>
    <el-button v-if="more" :loading="loading" @click="load">{{ failed?'重新加载':'加载更多' }}</el-button>
  </el-drawer>
</template>
<script setup>
import {onMounted,ref} from 'vue'
import {api} from '../api'
import {url} from './agent'
import AgentSnapshot from './AgentSnapshot.vue'
const props=defineProps({row:Object,center:Object,busy:Boolean})
const emit=defineEmits(['close','rollback'])
const open=ref(true), versions=ref([]), more=ref(true), loading=ref(false), failed=ref(false)
async function load(){
  if (loading.value) return
  loading.value=true
  try {
    const batch=await api.get(`${url}/${props.row.id}/versions`,{params:{before:versions.value.at(-1)?.version}})
    versions.value.push(...batch)
    more.value=batch.length>0 && batch.at(-1).version>1
    failed.value=false
  } catch { failed.value=true } finally { loading.value=false }
}
onMounted(load)
</script>
<style scoped>
p,small { font-size:13px; color:var(--muted); line-height:1.7 }
section { margin:24px 0 }
header { display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px; margin-bottom:10px }
</style>
