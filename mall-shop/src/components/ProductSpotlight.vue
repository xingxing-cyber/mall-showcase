<template>
  <section class="spotlight" @mouseenter="hover=true" @mouseleave="hover=false" @focusin="focused=true" @focusout="focused=false" :data-product="image" aria-label="首页精选" aria-roledescription="轮播图">
    <svg class="waves" viewBox="0 0 900 360" preserveAspectRatio="none" aria-hidden="true">
      <path v-for="n in 24" :key="n" :d="`M-30 ${294+n*3} C 284 ${390-n*10}, 533 ${n*24-230}, 924 ${87+n*8}`" />
    </svg>
    <router-link :key="item.bannerId ?? item.id" :to="`/products/${item.id}`" class="slide" aria-live="off">
      <div class="copy">
        <div class="kicker">
          <svg width="21" height="21" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M10 2C11 9 13 12 20 13C13 14 11 16 10 23C9 16 7 14 0 13C7 12 9 9 10 2ZM20 0Q20 4 24 5Q20 6 20 10Q19 6 15 5Q19 4 20 0Z"/></svg>
          {{ item.bannerId ? '商城精选' : '本周精选' }} <small>SHOP PICKS</small>
        </div>
        <h1 :title="item.name">{{ item.name }}</h1>
        <p>{{ item.subtitle }}</p>
        <div class="cta"><span class="link">查看详情 <el-icon><Right /></el-icon></span><span class="price">{{ item.price }}</span></div>
      </div>
      <div class="art"><img :src="image" alt="" /></div>
    </router-link>
    <template v-if="items.length > 1">
      <button class="pause" :aria-label="paused?'播放轮播':'暂停轮播'" @click="togglePlay"><el-icon><VideoPlay v-if="paused" /><VideoPause v-else /></el-icon></button>
      <div class="dots">
        <button v-for="(p,i) in items" :key="p.bannerId ?? p.id" :aria-label="`展示${p.name}`" :aria-pressed="i === index" @click="index = i" />
      </div>
      <div class="arrows">
        <button aria-label="上一件" @click="step(-1)"><el-icon><ArrowLeft /></el-icon></button>
        <button aria-label="下一件" @click="step(1)"><el-icon><ArrowRight /></el-icon></button>
      </div>
    </template>
  </section>
</template>

<script setup>
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { Right, ArrowLeft, ArrowRight, VideoPlay, VideoPause } from '@element-plus/icons-vue'
import { productImage } from '@/utils/productImage'

const props = defineProps({ items: { type: Array, required: true } })
const index = ref(0), hover = ref(false), focused = ref(false)
const paused = ref(window.matchMedia('(prefers-reduced-motion: reduce)').matches)
function togglePlay() {
  paused.value = !paused.value
  if (!paused.value) {
    focused.value = false
    hover.value = false
  }
}
let timer
onMounted(() => {
  timer = setInterval(() => {
    if (props.items.length>1 && !paused.value && !hover.value && !focused.value && !document.hidden) step(1)
  }, 5500)
})
onUnmounted(() => clearInterval(timer))
const item = computed(() => props.items[index.value] || props.items[0])
const image = computed(() => productImage(item.value.mainImage, 'spotlight'))
function step(delta) { index.value = (index.value + delta + props.items.length) % props.items.length }
</script>

<style scoped>
.pause { position:absolute; top:12px; right:12px; display:grid; place-items:center; width:32px; height:32px; background:#ffffffb3; border-radius:50%; font-size:19px; color:#273d61 }
.dots { max-width:60%; overflow-x:auto; scrollbar-width:none }
.spotlight {
  --sky: #b3cefc;
  --mist: #eef5ff;
  position: relative;
  isolation: isolate;
  overflow: hidden;
  border-radius: 24px;
  background: radial-gradient(ellipse 30% 105% at 63% 52%, #fff9, transparent), linear-gradient(110deg, var(--mist) 5%, var(--sky) 100%);
}
.spotlight[data-product="/demo/phone.svg"] { --sky: #cac1fa; --mist: #f4f2ff; }
.spotlight[data-product="/demo/laptop.svg"] { --sky: #9ad7eb; --mist: #f0faff; }
.waves { position: absolute; z-index: -1; width: 75%; right: 0; height: 100%; stroke: #fff; fill: none; opacity: .42; stroke-width: .95; mask-image: linear-gradient(90deg, transparent, black 37%); }
.slide { display: flex; align-items: center; height: clamp(300px, 27vw, 355px); animation: reveal .42s ease both; }
@keyframes reveal { from { opacity: .25; transform: translateX(10px); } }
.copy { padding-left: 7%; width: 51%; position: relative; z-index: 1; }
.kicker, .cta, .link, .arrows, .dots, .arrows button { display: flex; align-items: center; }
.kicker { color: var(--accent); font-size: 15px; font-weight: 650; gap: 7px; letter-spacing: 1px; }
.kicker small { font: 600 11px/1.1 Arial,sans-serif; letter-spacing: 1.8px; border-left: 1px solid #2856f65c; padding-left: 12px; margin-left: 4px; }
h1 { margin: 14px 0 10px; font-size: clamp(34px, 4vw, 56px); line-height: 1.22; font-weight: 750; letter-spacing: -.04em; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
p { font-size: clamp(15px, 1.35vw, 19px); color: #45546f; letter-spacing: .025em; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.cta { margin-top: 32px; gap: 24px; }
.link { border-radius: 28px; gap: 16px; background: var(--accent); color: white; padding: 13px 24px; font-size: 15px; font-weight: 550; transition: .2s; }
.link .el-icon { font-size: 19px; transition: transform .2s; }
.slide:hover .link { background: #183fce; }
.slide:hover .el-icon { transform: translateX(3px); }
.price { font-size: 26px; }
.art { position: absolute; inset: 4% 8% 5% 51%; }
.art img { position: relative; width: 100%; height: 100%; object-fit: contain; border-radius: 18px; }
.art::before { content: ''; position: absolute; bottom: -2%; left: 22%; width: 57%; height: 9%; border-radius: 50%; background: #2e529d40; filter: blur(12px); }
.spotlight[data-product="/demo/earphone.svg"] .art { inset: 0 8% 3% 50%; }
.arrows { position: absolute; bottom: 24px; right: 26px; gap: 10px; }
.arrows button { width: 36px; height: 36px; background: #ffffffad; border-radius: 50%; justify-content: center; color: #273d61; transition: background .2s; }
.arrows button:hover { background: white; }
.dots { position: absolute; left: 50%; bottom: 14px; transform: translateX(-50%); }
.dots button { padding: 10px 4px; }
.dots button::before { content: ''; display: block; width: 7px; height: 7px; background: #19366938; border-radius: 6px; transition: .25s; }
.dots button[aria-pressed="true"]::before { background: var(--accent); width: 24px; }
@media (max-width: 900px) {
  .copy { padding-left: 5%; }
  .arrows { bottom: 14px; right: 14px; }
  .art, .spotlight[data-product="/demo/earphone.svg"] .art { right: 4%; }
}
@media (max-width: 650px) {
  .spotlight { border-radius: 17px; }
  .slide { height: clamp(218px, 52vw, 260px); }
  .copy { width: 54%; margin-bottom: 10px; }
  .kicker { font-size: 12px; gap: 4px; }
  .kicker svg { width: 16px; }
  .kicker small, .arrows { display: none; }
  h1 { font-size: clamp(19px, 5.7vw, 32px); margin: 7px 0; }
  p { font-size: 12px; line-height: 1.6; }
  .cta { margin-top: 16px; gap: 10px; flex-wrap: wrap; }
  .price { font-size: 17px; }
  .link { font-size: 12px; padding: 8px 12px; gap: 4px; }
  .link .el-icon { font-size: 14px; }
  .art, .spotlight[data-product="/demo/earphone.svg"] .art { inset: 2% 0 8% 53%; }
  .art::before { bottom: 10%; }
  .dots { bottom: 3px; }
  .dots button { padding: 10px 7px; }
}
@media (max-width: 375px) { .cta .price { display: none; } }
</style>
