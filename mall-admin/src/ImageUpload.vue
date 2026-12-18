<template>
  <span class="upload-control">
    <input ref="picker" type="file" accept="image/png,image/jpeg" hidden @change="upload" />
    <el-button plain :icon="Upload" :loading="busy" @click="picker.click()">{{ label }}</el-button>
    <small>公开图片 · JPG / PNG · ≤ 3 MB</small>
  </span>
</template>
<script setup>
import { ref, onBeforeUnmount } from 'vue'
import { Upload } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api as request } from './api'

defineProps({ label: { type: String, default: '上传图片' } })
const emit = defineEmits(['uploaded', 'pending'])
const picker = ref(), busy = ref(false)
function finish() {
  if (busy.value) emit('pending', -1)
  busy.value = false
}
onBeforeUnmount(finish)
async function upload(event) {
  const file = event.target.files[0]
  event.target.value = ''
  if (!file || busy.value) return
  if (!['image/jpeg','image/png'].includes(file.type) || file.size > 3 * 1024 * 1024) {
    return ElMessage.warning('请选择 3 MB 以内的 JPG 或 PNG 图片')
  }
  const body = new FormData()
  body.append('file',file)
  busy.value = true
  emit('pending', 1)
  try {
    const url = await request.post('/media',body)
    if (busy.value) emit('uploaded',url)
  } catch { /* 请求拦截器已提示 */ } finally { finish() }
}
</script>
<style scoped>
.upload-control { display:flex; flex-wrap:wrap; gap:6px 12px; align-items:center; margin-block:8px }
small { color:var(--muted); font-size:12px; line-height:1.5 }
</style>

