<template>
  <div class="passage">
    <div v-for="(line,i) in lines" :key="i" :class="{heading:line.title,question:line.question}">
      <template v-for="(part,j) in line.parts" :key="j">
        <strong v-if="j%2">{{ part }}</strong><template v-else>{{ part }}</template>
      </template>
    </div>
  </div>
</template>
<script setup>
import { computed } from 'vue'
const props=defineProps({content:{type:String,required:true}})
// 只渲染标题和加粗，所有片段均按纯文本插值，文档中的 HTML、链接和图片不会执行或发起请求。
const lines=computed(()=>props.content.split('\n').map(text=>{
  const title=/^#{1,6}\s+/.test(text)
  const parts=text.replace(/^#{1,6}\s+/,'').split(/\*\*([^*]+)\*\*/g)
  return {title,parts,question:!parts[0] && /[?？]$/.test(parts[1]||'')}
}))
</script>
<style scoped>
.passage { line-height:1.8; color:var(--ink); overflow-wrap:anywhere; white-space:pre-wrap; margin-top:10px; font-size:14px }
.passage>div:empty { height:6px }
.heading { font-size:13px; font-weight:600; color:var(--accent); margin-bottom:6px }
.question strong:first-child { display:block; margin-bottom:5px; font-size:15px }
</style>
