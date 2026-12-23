<template>
  <el-button v-if="!$demo" :icon="Download" :loading="loading" title="按当前查询结果导出全部匹配记录（最多一万行）" @click="download">导出 Excel</el-button>
</template>
<script setup>
import { ref } from 'vue'
import { Download } from '@element-plus/icons-vue'
import { api } from './api'
const props = defineProps({ resource:String, name:String, params:Object })
const loading = ref(false)
async function download() {
  loading.value = true
  try {
    const file = await api.get(`/admin/${props.resource}/export`, {params:props.params,responseType:'blob',timeout:60000})
    const link = document.createElement('a')
    link.href = URL.createObjectURL(file)
    link.download = `${props.name}-${new Date().toLocaleDateString('sv-SE')}.xlsx`
    link.click()
    setTimeout(() => URL.revokeObjectURL(link.href), 30000)
  } catch { /* 拦截器已提示 */ } finally { loading.value = false }
}
</script>
