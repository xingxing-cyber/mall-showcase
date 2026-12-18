<template>
  <div class="rich">
    <template v-for="(block,i) in parsed" :key="i">
      <div v-if="block.type==='table'" class="scroll">
        <table>
          <thead><tr><th v-for="(cell,j) in block.headers" :key="j"><Inline :text="cell" /></th></tr></thead>
          <tbody><tr v-for="(row,k) in block.rows" :key="k"><td v-for="(cell,j) in row" :key="j"><Inline :text="cell" /></td></tr></tbody>
        </table>
      </div>
      <component v-else-if="block.items" :is="block.type">
        <li v-for="(item,j) in block.items" :key="j"><Inline :text="item" /></li>
      </component>
      <h4 v-else-if="block.type==='heading'"><Inline :text="block.text" /></h4>
      <p v-else><Inline :text="block.text" /></p>
    </template>
  </div>
</template>
<script setup>
import { computed, h } from 'vue'
import { blocks } from './format'
const props = defineProps({ text:{ type:String, required:true } })
const parsed = computed(() => blocks(props.text))
// 所有来自模型或知识库的内容都只作为文本节点显示。
const Inline = ({text}) => text.split(/\*\*([^*]+)\*\*/g).map((part,i) => i%2 ? h('strong',part) : part)
</script>
<style scoped>
.rich { overflow-wrap:anywhere; line-height:1.75 }
.rich > * { margin:0 }
.rich > * + * { margin-top:7px }
.rich > * + h4 { margin-top:14px }
h4 { font-size:1.04em }
ul,ol { padding-left:1.45em }
li + li { margin-top:5px }
li::marker { color:var(--accent); font-weight:600 }
.scroll { max-width:100%; overflow-x:auto; border:1px solid var(--line); border-radius:10px }
table { border-collapse:collapse; width:100%; font-size:13px; text-align:left }
th,td { padding:7px 10px; min-width:5em; border-bottom:1px solid var(--line) }
th { background:var(--tint) }
tr:last-child td { border-bottom:none }
</style>
