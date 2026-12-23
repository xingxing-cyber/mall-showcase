<template>
  <main class="showcase">
    <header>
      <div class="brand"><img :src="brand.logo" alt=""><span>{{ brand.name }}</span></div>
      <a :href="previewUrl">只读后台 ↗</a>
    </header>
    <section class="hero">
      <div class="intro">
        <span class="eyebrow">JAVA × AI AGENT　 /　项目体验</span>
        <h1>一套办公装备，<br>怎样买更划算？</h1>
        <p>挑一台轻薄笔记本和一副降噪耳机，看看导购如何从商品库选规格、找优惠，再核对你的预算。</p>
        <button class="browse" :disabled="busy" @click="enter('/')">{{ user.isLoggedIn ? '继续逛商城' : '一键进入商城' }} →</button>
      </div>
      <div class="art" aria-hidden="true"><img src="/demo/laptop.svg" alt=""><img src="/demo/earphone.svg" alt=""></div>
    </section>
    <section class="workbench">
      <div class="task">
        <h2>导购工具演示</h2>
        <p>按固定步骤实时调用 Java 只读工具。无需 API Key，不调用大模型，也不会下单。</p>
        <form @submit.prevent="enter('run')">
          <label for="budget">总预算（元）</label>
          <div class="controls">
            <input id="budget" v-model.number="budget" type="number" required min="1" max="999999" step="1" :disabled="busy" @input="result=null">
            <button type="submit" :disabled="busy">{{ busy==='run' ? '试算中…' : result ? '重新试算' : '运行导购' }}</button>
          </div>
        </form>
        <div class="links"><button :disabled="busy" @click="enter('/orders')">查看示例订单 →</button><button :disabled="busy" @click="enter('/cart')">体验购物车 →</button></div>
      </div>
      <div class="trace" aria-live="polite">
        <template v-if="result">
          <div class="summary"><strong>¥{{ result.after.payAmount }}</strong><span :class="{over:!result.after.withinBudget}">{{ result.after.withinBudget ? '预算内' : `超出 ¥${result.after.overBudget}` }}</span></div>
          <p>用券前 ¥{{ result.before.payAmount }} · 优惠 ¥{{ result.after.couponDiscount }} · 含运费 ¥{{ result.after.freight }}</p>
          <p v-for="item in result.after.items" :key="item.skuId">{{ item.name }} · {{ item.skuName }}　¥{{ item.unitPrice }}</p>
          <ol><li v-for="(step,i) in result.steps" :key="i"><div>{{ step.label }}<code>{{ step.tool }}</code></div><small>{{ step.elapsedMs }} ms</small></li></ol>
        </template>
        <template v-else>
          <h3>执行步骤</h3>
          <ol><li v-for="step in plan" :key="step[0]"><div>{{ step[0] }}<code>{{ step[1] }}</code></div></li></ol>
          <p>{{ busy==='run' ? '正在读取商品与优惠信息…' : '运行后查看实际价格、预算差额和每步耗时。' }}</p>
        </template>
      </div>
    </section>
    <footer>首次体验自动创建独立访客账号，1 小时后失效并定期清理。所有订单与地址均为示例，请勿填写真实个人信息。</footer>
  </main>
</template>
<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { brand } from '@/brand'
import { previewUrl } from '@/demo'
import { useUserStore } from '@/stores/user'
import request from '@/utils/request'
const user=useUserStore(), router=useRouter()
const budget=ref(6400), busy=ref(null), result=ref(null)
const plan=[['搜索两件商品，按规格选价','searchProducts'],['计算含运费的组合价格','calculateOrderPrice'],['查找适用优惠券并重新计价','getAvailableCoupons']]
async function enter(target) {
  if (busy.value) return
  busy.value=target
  try {
    if (!user.isLoggedIn) user.accept(await request.post('/demo/guest'))
    if (target==='run') result.value=await request.post('/demo/replay',null,{params:{budget:budget.value}})
    else await router.push(target)
  } catch { result.value=null /* 由请求拦截器提示错误，并在会话过期后清除身份 */ }
  finally { busy.value=null }
}
</script>
<style scoped>
.showcase .brand { font-size:20px }
.showcase { width:min(1080px,92%); margin:auto; padding:24px 0 36px }
header,.controls,.summary,li,.links { display:flex;align-items:center;justify-content:space-between;gap:12px }
header { margin-bottom:24px }
header a,.links button,.browse { color:#244cc6;font-weight:600;font-size:15px }
.hero { position:relative;isolation:isolate;overflow:hidden;border-radius:30px;background:linear-gradient(112deg,#eff4ff 25%,#e0edff 70%,#def7f1);padding:clamp(28px,5vw,60px) }
.intro { max-width:53% }
.eyebrow { color:#244cc6;font:600 13px/1.5 ui-monospace,monospace;letter-spacing:1.5px }
h1 { font-size:clamp(36px,4.8vw,58px);line-height:1.18;letter-spacing:-.045em;margin:19px 0 }
p,footer { font-size:15px;line-height:1.8;color:#53627b }
.intro p { max-width:415px }
.browse { margin-top:22px }
.art { position:absolute;z-index:-1;right:3%;width:46%;top:50%;transform:translateY(-50%);aspect-ratio:1.35 }
.art img { position:absolute;width:96%;filter:drop-shadow(0 20px 18px #29457622) }
.art img+img { width:38%;right:-1%;bottom:0;transform:rotate(9deg) }
.workbench { display:grid;grid-template-columns: .94fr 1.06fr;gap:4%;margin-top:24px;padding:clamp(18px,3vw,36px);border:1px solid var(--line);border-radius:26px;box-shadow:0 12px 32px #15265508 }
h2 { margin-bottom:8px;font-size:25px }
form { margin:28px 0 22px }
label,h3 { font-size:16px;font-weight:650 }
.controls { margin-top:10px }
input { flex:1;min-width:0;width:100%;height:49px;font-size:21px;font-weight:650;border:1px solid #d3dbea;border-radius:12px;padding:0 15px;color:var(--ink) }
.controls button { flex:none;border-radius:12px;background:var(--accent);color:white;height:49px;padding:0 23px;font-weight:600 }
button:disabled { opacity:.6;cursor:wait }
.links { justify-content:flex-start;gap:20px;flex-wrap:wrap }
.trace { padding:22px 26px;background:var(--soft);border-radius:18px }
.trace p,footer { font-size:13px }
.summary { justify-content:flex-start;margin-bottom:4px }
.summary strong { font-size:29px;line-height:1.15;letter-spacing:-1px }
.summary span { font-size:13px;font-weight:650;color:#06745b }
.summary .over { color:#ac4803 }
ol { list-style:none;margin:14px 0;padding:0;counter-reset:step }
li { justify-content:start;line-height:1.4;font-size:14px;counter-increment:step }
li+li { margin-top:12px }
li::before { content:counter(step,decimal-leading-zero);color:#3455bf;font:600 13px monospace }
code,small { color:#64728a;font-size:12px }
code { display:block;margin-top:2px }
small { margin-left:auto;white-space:nowrap }
footer { margin-top:20px;text-align:center }
@media(max-width:720px){.workbench { grid-template-columns:1fr;gap:24px }.intro { max-width:none }.art { position:relative;transform:none;top:auto;right:auto;margin:0 auto -14px;width:74%;max-width:300px }.trace { padding:18px }.hero { padding:26px }.intro p { font-size:14px }.links { gap:13px }.controls button { padding:0 16px }.showcase .brand { font-size:18px }}
</style>
