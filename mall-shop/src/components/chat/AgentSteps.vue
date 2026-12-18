<template>
  <details :open="!trace && !failed" class="trace">
    <summary>
      <strong>{{ trace ? `${trace.name} V${trace.version}` : failed ? '已中断' : '导购处理中' }}</strong>
      <span v-if="trace">{{ reasons[trace.reason] || '已停止' }} · {{ trace.rounds }} 轮 · {{ duration(trace.elapsedMs) }}</span>
      <span v-else>已执行 {{ live.length }} 步</span>
    </summary>
    <ol v-if="steps.length">
      <li v-for="step in steps" :key="step.number">
        <span>{{ step.number }}. {{ step.label }}</span>
        <span :class="{error:!step.success}">{{ step.success?'完成':'失败' }} · {{ duration(step.elapsedMs) }}</span>
      </li>
    </ol>
    <span v-else>本次未执行工具</span>
  </details>
</template>
<script setup>
import { computed } from 'vue'
const props=defineProps({trace:Object,live:Array,failed:Boolean})
const steps=computed(()=>props.trace?.steps ?? props.live ?? [])
const duration=ms=>ms<1000?`${ms} ms`:`${(ms/1000).toFixed(1)} 秒`
const reasons={DONE:'已完成',NO_MATCH:'没有匹配',NO_EVIDENCE:'缺少依据',NO_QUOTE:'未完成试算',
  TOOL_ERROR:'工具校验失败',REVOKED:'配置已变更',TIMEOUT:'已超时',TOKEN_LIMIT:'Token 达限',
  CONTEXT_LIMIT:'上下文达限',STEP_LIMIT:'步数达限',COST_LIMIT:'费用达限',DENIED:'工具未授权',
  UNVERIFIED:'数据未核实',REPEATED:'重复调用',INVALID_RESPONSE:'响应异常',MODEL_ERROR:'模型不可用'}
</script>
<style scoped>
.trace { margin-bottom:10px; padding-bottom:9px; border-bottom:1px solid var(--line); color:var(--muted); font-size:12px }
summary { cursor:pointer; color:var(--accent) }
strong { margin-right:8px }
ol { padding:0; margin:6px 0 0 }
li { display:flex; justify-content:space-between; gap:10px; line-height:2 }
.error { color:var(--el-color-danger) }
</style>
