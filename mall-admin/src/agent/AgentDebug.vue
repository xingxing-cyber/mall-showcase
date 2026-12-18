<template>
  <el-dialog v-model="open" append-to-body width="min(520px,94vw)" :title="draft?'调试草稿':`调试发布版本 V${row.published}`" @closed="emit('close')">
    <p>仅校验配置引用和只读工具，不连接大模型。不验证密钥、生成回答或扣费。</p>
    <el-skeleton v-if="!result && loading" :rows="3" animated />
    <el-button v-else-if="!result" @click="run('')">重新检查</el-button>
    <template v-if="result">
      <el-tag type="success" class="passed">配置检查通过</el-tag>
      <AgentSnapshot :config="result.config" :center="center" />
      <form v-if="result.config.tools.includes('searchProducts')" @submit.prevent="run(term.trim())">
        <el-input aria-label="商品关键词" v-model="term" maxlength="80" placeholder="输入商品关键词，例如：耳机" :disabled="loading" />
        <el-button native-type="submit" type="primary" :loading="loading" :disabled="!term.trim()">试搜商品</el-button>
      </form>
      <p v-else>未授权商品搜索，本次仅检查配置。</p>
      <p v-if="searched">“{{ searched }}” · {{ result.products.length ? '最多展示 5 件在售商品' : '未找到有库存的商品' }}</p>
      <div class="product" v-for="p in result.products" :key="p.id">
        <strong>{{ p.name }}</strong><span>{{ money(p.minPrice) }} 起 · 库存 {{ p.totalStock }}</span>
      </div>
    </template>
  </el-dialog>
</template>
<script setup>
import {ref,onMounted} from 'vue'
import {api,money} from '../api'
import {url} from './agent'
import AgentSnapshot from './AgentSnapshot.vue'
const props=defineProps({row:Object,draft:Object,center:Object})
const emit=defineEmits(['close'])
const open=ref(true),result=ref(null),term=ref(''),searched=ref(''),loading=ref(false)
async function run(keyword){
  if (loading.value) return
  loading.value=true
  try {
    result.value=props.draft ? await api.post(`${url}/preview`,{config:props.draft,keyword}) :
      await api.post(`${url}/${props.row.id}/debug`,{version:props.row.published,keyword})
    searched.value=keyword
  } catch { result.value=null } finally { loading.value=false }
}
onMounted(()=>run(''))
</script>
<style scoped>
p { margin:10px 0; line-height:1.7; color:var(--muted); overflow-wrap:anywhere }
.passed { margin-bottom:12px }
form,.product { display:flex; gap:12px; margin-top:16px }
.product { flex-wrap:wrap; justify-content:space-between; border-top:1px solid var(--line); padding-top:12px; overflow-wrap:anywhere }
</style>
