<template>
  <section class="snapshot">
    <b>{{ avatars[config.avatar] }} {{ config.name }}</b>
    <p v-if="config.description">{{ config.description }}</p>
    <p>{{ modelLabel(center,config.modelRef) }}　/　{{ knowledgeLabel(center,config.indexId) }}</p>
    <p>工具：{{ config.tools.map(key=>center.tools.find(t=>t.key===key)?.label || key).join('、') || '无' }}</p>
    <p>上限：{{ config.maxSteps }} 步 · {{ config.maxTokens }} Token · {{ config.timeoutSeconds }} 秒</p>
    <details><summary>角色提示词</summary><p class="prompt">{{ config.prompt }}</p></details>
  </section>
</template>
<script setup>
import { avatars, knowledgeLabel, modelLabel } from './agent'
defineProps({config:Object,center:Object})
</script>
<style scoped>
.snapshot { background:var(--soft); padding:16px; border-radius:12px; font-size:13px; line-height:1.7; overflow-wrap:anywhere; color:var(--ink) }
p,details { margin-top:5px }
p { color:var(--muted) }
summary { color:var(--accent); cursor:pointer }
.prompt { white-space:pre-wrap; max-height:240px; overflow:auto }
</style>
