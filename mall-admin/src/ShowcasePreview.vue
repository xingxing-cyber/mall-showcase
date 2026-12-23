<template>
  <main class="preview">
    <header><div><img :src="logo" alt="">运营后台 <span>只读预览</span></div><a :href="shop">返回导购体验 ↗</a></header>
    <section class="overview">
      <div class="heading"><h1>演示站概览</h1><button :disabled="busy" @click="load">{{ busy ? '加载中…' : '刷新数据' }}</button></div>
      <p>仅统计有效访客的示例订单，不包含实际交易。当前环境不开放客户明细、密钥、日志和管理操作。</p>
      <p v-if="failed" role="alert">暂时无法读取数据，请刷新重试。</p>
      <div v-if="data" class="metrics">
        <div v-for="(label,key) in labels" :key="key"><span>{{ label }}</span><strong>{{ data.counts[key] }}</strong></div>
      </div>
    </section>
    <section v-if="data" class="tools">
      <h2>Agent 工具中心</h2>
      <p>来自 Java 工具注册表。导购示例只调用标记为「演示使用」的工具，不请求外部模型。</p>
      <article v-for="t in data.tools" :key="t.key">
        <div><b>{{ t.label }}</b><code>{{ t.key }}</code></div>
        <p>{{ t.description }}</p><span :class="{active:t.replay}">{{ t.replay ? '演示使用' : '仅展示' }}</span>
      </article>
    </section>
  </main>
</template>
<script setup>
import { ref, onMounted } from 'vue'
const logo=import.meta.env.BASE_URL+'brand.svg'
const shop=import.meta.env.DEV && location.port==='5184' ? `${location.protocol}//${location.hostname}:5183/showcase` : '/showcase'
const data=ref(null),busy=ref(false),failed=ref(false)
const labels={guests:'有效访客', orders:'示例订单', products:'在售商品'}
async function load() {
  busy.value=true
  failed.value=false
  try {
    const res=await fetch('/api/demo/overview',{cache:'no-store',signal:AbortSignal.timeout(10000)}).then(r=>r.json())
    if (res.code!==0) throw new Error()
    data.value=res.data
  } catch { failed.value=true }
  finally { busy.value=false }
}
onMounted(load)
</script>
<style scoped>
.preview { width:min(1060px,93%);margin:auto;padding:25px 0 60px;line-height:1.6 }
header,header div,.heading { display:flex;gap:12px;align-items:center;justify-content:space-between }
header { margin-bottom:26px;flex-wrap:wrap }
header div { font-size:20px;font-weight:700 }
img { width:36px }
a { color:var(--accent);text-decoration:none;font-weight:600 }
header span,article span { font-size:13px;border-radius:7px;padding:4px 9px;background:var(--soft);color:var(--muted);white-space:nowrap }
header span,.active { background:#e4f7f0;color:#08634a }
section { border-radius:22px;padding:clamp(20px,4vw,36px) }
.overview { background:linear-gradient(125deg,#1838ac,#386ef1);color:white }
h1,h2,p { margin:0 }
h1 { font-size:26px }
h2 { font-size:21px }
section>p { margin-top:8px;color:var(--muted) }
.overview p { color:#edf3ff }
button { border:1px solid #ffffff70;color:white;background:#ffffff14;cursor:pointer;border-radius:10px;padding:8px 12px }
.metrics { display:grid;grid-template-columns:repeat(3,1fr);margin-top:24px;border-top:1px solid #ffffff45;padding-top:21px }
strong { display:block;font-size:32px }
.tools { margin-top:22px;background:white;border:1px solid var(--line) }
.tools>p { margin-bottom:24px }
article { display:grid;align-items:center;grid-template-columns:minmax(186px,25%) 1fr 80px;gap:18px;padding:18px 0;border-top:1px solid var(--line) }
article span { justify-self:end }
article p { color:#485974 }
code { display:block;font-size:12px;color:var(--muted);margin-top:4px }
@media(max-width:660px){ article { grid-template-columns:1fr auto;gap:10px }article p { grid-column:1 / -1;grid-row:2 }h1 { font-size:20px }.metrics span { font-size:13px } }
</style>
