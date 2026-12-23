<template>
  <div class="runner" v-if="tool">
    <p>本地只读 · 不调用大模型。试算和查询优惠券使用当前登录账号，不会下单或加购。</p>
    <nav aria-label="选择工具">
      <button v-for="t in tools" :key="t.key" :aria-pressed="tool.key===t.key" :disabled="busy" @click="selected=t.key">
        <strong>{{ t.label }}</strong><code>{{ t.key }}</code>
      </button>
    </nav>
    <p>{{ tool.description }}</p>
    <details :key="tool.key"><summary>参数定义 · JSON Schema</summary><pre>{{ pretty(tool.inputSchema) }}</pre></details>
    <el-form :disabled="busy" label-position="top" @submit.prevent="run">
      <template v-if="basket">
        <header><b>选中规格 · {{ lines.length }}</b>
          <el-button link type="primary" @click="demo">填入演示组合</el-button>
        </header>
        <p>可从商品搜索中选择规格，或输入 SKU ID。示例使用初始商品库的规格 #5 和 #3。</p>
        <div class="line" v-for="(line,i) in lines" :key="i">
          <el-input-number :aria-label="`第 ${i+1} 行 SKU ID`" v-model="line.skuId" :min="1" :controls="false" :precision="0" placeholder="SKU ID" />
          <el-input-number v-if="!compare" :aria-label="`第 ${i+1} 行数量`" v-model="line.quantity" :min="1" :max="99" :precision="0" controls-position="right" />
          <span>{{ line.original && line.skuId===line.original ? line.name : '手动输入' }}</span>
          <el-button link type="danger" @click="lines.splice(i,1)">移除</el-button>
        </div>
        <el-button class="add" :disabled="lines.length>=(compare?4:10)" @click="lines.push({quantity:1})">＋ 添加规格</el-button>
      </template>
      <div class="fields">
        <el-form-item v-for="field in fields" :key="field" :label="labels[field] || field" :required="tool.inputSchema.required?.includes(field)">
          <el-input v-if="field==='keyword'" v-model="values.keyword" maxlength="80" clearable placeholder="输入商品名或规格" />
          <el-input-number v-else v-model="values[field]" :controls="false" :min="minimum(field)" :max="field==='quantity'?99:undefined"
                           :precision="['maxPrice','budget'].includes(field)?2:0" :placeholder="tool.inputSchema.required?.includes(field)?'必填':'选填'" />
        </el-form-item>
      </div>
      <div class="submit">
        <el-button type="primary" native-type="submit" :loading="busy">运行 · {{ tool.label }}</el-button>
        <small v-if="!basket && lines.length">已选 {{ lines.length }} 个规格，可切换工具试算或对比</small>
      </div>
    </el-form>
    <el-alert v-if="error" :title="error" type="warning" :closable="false" />
    <section v-if="result" aria-live="polite">
      <header><b>{{ result.success?'执行成功':'执行失败 · '+result.code }}</b><small>{{ result.elapsedMs }} ms</small></header>
      <el-alert v-if="!result.success" :title="result.message" type="error" :closable="false" />
      <ToolOutput v-else :tool="tool.key" :output="result.output" :selected="lines.map(l=>l.skuId)" :canPick="canPick"
                  :canQuote="tools.some(t=>t.key==='calculateOrderPrice')" @pick="pick" @coupon="useCoupon" />
      <details><summary>查看输入与输出</summary><pre>{{ pretty({输入:lastCall,输出:result}) }}</pre></details>
    </section>
  </div>
</template>
<script setup>
import { computed, ref, watch } from 'vue'
import { api, useAuth } from '../api'
import { argumentsFor, requestFor, validateLines } from './tools'
import ToolOutput from './ToolOutput.vue'
const auth=useAuth()
const props=defineProps({tools:Array,row:Object,draft:Object})
const labels={keyword:'搜索关键词',maxPrice:'最高单价（元）',spuId:'商品 ID',skuId:'SKU ID',quantity:'需求数量',points:'抵扣积分',budget:'总预算（元）',couponId:'优惠券 ID'}
const selected=ref(props.tools.find(t=>t.key==='searchProducts')?.key || props.tools[0]?.key)
const tool=computed(()=>props.tools.find(t=>t.key===selected.value))
const values=ref({keyword:'耳机',quantity:1}), lines=ref([])
const fields=computed(()=>Object.keys(tool.value.inputSchema.properties).filter(k=>!['items','skuIds'].includes(k)))
const compare=computed(()=>selected.value==='compareProducts')
const basket=computed(()=>compare.value || !!tool.value.inputSchema.properties.items)
const canPick=computed(()=>props.tools.some(t=>['checkStock','compareProducts','getAvailableCoupons','calculateOrderPrice'].includes(t.key)))
const args=computed(()=>argumentsFor(tool.value.inputSchema,values.value,lines.value))
const busy=ref(false), error=ref(''), result=ref(null), lastCall=ref(null)
// 选品变更后旧券和抵扣数量可能已不适用，不把它们静默带入新组合。
watch(lines,()=>{ values.value.couponId=values.value.points=undefined },{deep:true})
const pretty=value=>JSON.stringify(value,null,2)
const minimum=key=>['points','maxPrice','budget'].includes(key)?0:1
watch([selected,()=>pretty(args.value)],()=>{result.value=null;error.value=''},{flush:'sync'})
function demo(){
  lines.value=[{skuId:5,quantity:1},{skuId:3,quantity:1}]
  values.value.budget=6500
  values.value.points=values.value.couponId=undefined
}
function pick(p,v){
  const found=lines.value.findIndex(l=>l.skuId===v.skuId)
  if(found>=0) return lines.value.splice(found,1)
  if(lines.value.length>=10){error.value='选品最多 10 个规格';return}
  values.value.spuId=p.spuId
  values.value.skuId=v.skuId
  lines.value.push({skuId:v.skuId,quantity:1,name:v.skuName,original:v.skuId})
  error.value=''
}
function useCoupon(id){ values.value.couponId=id;selected.value='calculateOrderPrice' }
async function run(){
  if(busy.value) return
  result.value=null
  error.value=basket.value?validateLines(lines.value,compare.value):''
  if(!error.value && tool.value.inputSchema.required?.some(k=>args.value[k]==null || args.value[k]==='')) error.value='请填写必填参数'
  if(error.value) return
  busy.value=true
  lastCall.value={tool:selected.value,arguments:args.value}
  try {
    const [path,body]=auth.demo ? ['/demo/tools/test',lastCall.value] : requestFor(lastCall.value,props.row,props.draft)
    const data=await api.post(path,body)
    result.value=props.row || props.draft ? data.execution : data
  } catch { error.value='请求未完成，请检查权限、配置与发布版本后重试。' }
  finally { busy.value=false }
}
</script>
<style scoped>
.runner { color:var(--ink); font-size:14px; line-height:1.6 }
p,small,code,.line span { color:var(--muted); font-size:13px; overflow-wrap:anywhere }
nav,.fields { display:grid; grid-template-columns:repeat(3,minmax(0,1fr)); gap:10px; margin:16px 0 }
nav button { text-align:left; border:1px solid var(--line); border-radius:12px; padding:12px; background:white; color:var(--ink); cursor:pointer; transition:background .2s,border-color .2s }
nav button[aria-pressed=true] { border-color:var(--accent); background:var(--tint); color:var(--accent) }
code { display:block; font-size:12px; margin-top:6px }
header,.submit,.line { display:flex; gap:10px; align-items:center; flex-wrap:wrap; margin:10px 0 }
header { justify-content:space-between }
.line span { flex:1; min-width:50px }
.line .el-input-number { min-width:0; width:100px }
.fields { grid-template-columns:repeat(auto-fit,minmax(min(180px,100%),1fr)) }
.fields .el-input-number { width:100% }
.el-form-item { margin:0 }
.add { margin:8px 0 }
section { border-top:1px solid var(--line); padding-top:10px; margin-top:18px }
summary { color:var(--accent); cursor:pointer; font-size:13px; margin:12px 0 }
pre { padding:14px; border-radius:12px; background:var(--soft); font-size:12px; max-height:280px; overflow:auto; white-space:pre-wrap; overflow-wrap:anywhere }
@media(max-width:560px){nav { grid-template-columns:repeat(2,minmax(0,1fr)) }.line span { display:none }nav button { padding:9px }code { font-size:10px }}
</style>
