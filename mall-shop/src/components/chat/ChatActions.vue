<template>
  <div class="tools">
    <template v-if="message.messageId">
      <button :disabled="saving" :aria-pressed="positive" @click="rate('有帮助')"><el-icon><CircleCheck /></el-icon>有帮助</button>
      <button :disabled="saving" :aria-pressed="!!message.feedback && !positive" :aria-expanded="expanded" @click="expanded=!expanded; emit('expand')">
        <el-icon><CircleClose /></el-icon>{{ message.feedback && !positive ? message.feedback : '没帮助' }}
      </button>
    </template>
    <button v-if="last" :disabled="busy" @click="emit('retry')"><el-icon><RefreshRight /></el-icon>{{ message.failed?'重试':'重新回答' }}</button>
  </div>
  <div v-if="expanded" class="reasons">
    <span>哪里需要改进？</span>
    <button v-for="r in reasons" :key="r" :disabled="saving" @click="rate(r)">{{ r }}</button>
  </div>
</template>
<script setup>
import { computed, ref } from 'vue'
import { CircleCheck, CircleClose, RefreshRight } from '@element-plus/icons-vue'
import request from '@/utils/request'
const props = defineProps({message:Object,last:Boolean,busy:Boolean})
const emit = defineEmits(['retry','rated','expand'])
const saving=ref(false), expanded=ref(false)
const positive=computed(()=>props.message.feedback==='有帮助')
const reasons=['答非所问','信息不准确','不够详细','其他原因']
async function rate(rating) {
  if (saving.value) return
  saving.value=true
  try {
    await request.put(`/ai/messages/${props.message.messageId}/feedback`,{rating})
    emit('rated',rating)
    expanded.value=false
  } catch { /* 请求拦截器提示 */ } finally { saving.value=false }
}
</script>
<style scoped>
.tools,.reasons,button { display:flex; align-items:center; gap:4px; flex-wrap:wrap; color:var(--muted); font-size:12px }
.tools { margin:6px 0 0; gap:4px 12px }
button { padding:4px 0 }
button:hover,button[aria-pressed=true] { color:var(--accent) }
.reasons { gap:8px; padding-top:6px }
.reasons span { flex-basis:100% }
.reasons button { padding:4px 9px; border-radius:8px; background:white; border:1px solid var(--line) }
</style>
