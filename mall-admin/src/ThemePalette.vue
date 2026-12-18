<template>
  <el-popover trigger="click" placement="bottom-end" :width="310" :show-arrow="false"
              :popper-style="{ maxWidth:'calc(100vw - 24px)', padding:'18px', borderRadius:'16px' }"
              @before-enter="draft = chosen">
    <template #reference>
      <button type="button" class="theme-trigger" aria-label="主题调色盘" title="主题调色盘">
        <svg width="21" height="21" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path d="M12 2.5a9.5 9.5 0 1 0 0 19c1.8 0 2.4-1.5 1.5-2.9-1.1-1.7-.2-3.6 2.1-3.6h1.9c2.6 0 4-1.7 4-4.2 0-4.4-4.4-8.3-9.5-8.3Z" stroke="currentColor" stroke-width="1.8"/>
          <g fill="currentColor"><circle cx="7" cy="13.5" r="1.4"/><circle cx="8.3" cy="8.8" r="1.4"/><circle cx="13" cy="7" r="1.4"/><circle cx="17.1" cy="10" r="1.4"/></g>
        </svg>
        <span>主题色</span>
      </button>
    </template>
    <section aria-label="后台主题色" class="palette">
      <header><h3>主题色</h3><button type="button" class="reset" @click="reset">恢复默认</button></header>
      <div class="styles" role="group" aria-label="界面风格">
        <button v-for="(name, mode) in modes" :key="mode" type="button" :aria-pressed="styleMode===mode" @click="styleMode=mode">
          <span class="preview" :class="mode" aria-hidden="true"></span>{{ name }}
        </button>
      </div>
      <div class="swatches">
        <button v-for="[name,hex] in presets" :key="hex" type="button" :title="name" :aria-label="name"
                :aria-pressed="chosen===hex" :style="{'--swatch':hex}" @click="select(hex)">
          <el-icon v-if="chosen===hex"><Check /></el-icon>
        </button>
      </div>
      <div class="custom">
        <label class="picker" :style="{background:chosen}" title="自定义颜色">
          <input type="color" aria-label="自定义颜色" :value="chosen" @input="select($event.target.value)">
        </label>
        <label for="theme-hex">{{ selectedName }}</label>
        <input id="theme-hex" class="hex" aria-label="十六进制颜色" :value="draft" spellcheck="false"
               :aria-invalid="!valid" placeholder="#2856F6" @input="edit($event.target.value)" @keydown.enter="valid && select(valid)" />
      </div>
      <small role="status" :class="{error:!valid}">{{ tip }}</small>
    </section>
  </el-popover>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Check } from '@element-plus/icons-vue'
import { defaultColor, normalizeHex, presets, themeColors } from './theme'

const key = 'ops-theme-color'
const styleKey = 'ops-theme-style'
const modes = { light: '清爽', vivid: '浓彩' }
const defaultMode = 'light'
const styleMode = ref(localStorage.getItem(styleKey) === 'vivid' ? 'vivid' : defaultMode)
const chosen = ref(normalizeHex(localStorage.getItem(key)) || defaultColor)
const draft = ref(chosen.value)
const valid = computed(() => normalizeHex(draft.value))
const theme = computed(() => themeColors(chosen.value))
const selectedName = computed(() => presets.find(([,color]) => color === chosen.value)?.[0] || '自定义')
const tip = computed(() => {
  if (!valid.value) return '请输入 6 位十六进制色值，例如 #2856F6'
  if (theme.value.accent !== chosen.value) return `为保证可读性，主色已加深至 ${theme.value.accent}`
  return '点击色块自定义，颜色自动保存在本机。'
})
function select(value) {
  chosen.value = draft.value = value.toUpperCase()
}
function reset() {
  styleMode.value = defaultMode
  select(defaultColor)
}
function edit(value) {
  draft.value = value
  if (valid.value) chosen.value = valid.value
}
watch(chosen, color => {
  if (color === defaultColor) localStorage.removeItem(key)
  else localStorage.setItem(key, color)
})

// 弹窗、下拉菜单会挂载到 body，需要与侧栏共享根节点的主题变量。
const root = document.documentElement
function resetStyle() {
  root.removeAttribute('data-ops-theme')
  root.style.removeProperty('--accent')
  root.style.removeProperty('--el-color-primary-rgb')
}
watch(styleMode, mode => {
  if (mode === defaultMode) localStorage.removeItem(styleKey)
  else localStorage.setItem(styleKey, mode)
})
watch([theme, styleMode], ([{ accent, rgb }, mode]) => {
  root.style.setProperty('--accent', accent)
  root.style.setProperty('--el-color-primary-rgb', rgb)
  root.setAttribute('data-ops-theme', mode)
}, { immediate: true })
onBeforeUnmount(resetStyle)
</script>

<style scoped>
button { border:none; background:none; padding:0; cursor:pointer; font-size:inherit }
.theme-trigger { display:flex; align-items:center; justify-content:center; flex:none; gap:7px; white-space:nowrap; height:36px; padding:0 12px; background:var(--accent); color:white; border-radius:11px; font-size:14px; font-weight:550 }
.theme-trigger:hover,.theme-trigger[aria-expanded=true] { background:var(--el-color-primary-dark-2) }
.palette { color:var(--ink); max-height:calc(100dvh - 120px); overflow:auto; padding:4px; margin:-4px }
header,.custom { display:flex; align-items:center; gap:10px }
header { justify-content:space-between }
.reset { font-size:13px; color:var(--accent); padding:4px 0 }
.reset:hover { text-decoration:underline }
.styles { display:grid; grid-template-columns:1fr 1fr; gap:10px; margin:14px 0 22px }
.styles button { display:flex; gap:9px; align-items:center; justify-content:center; padding:9px 0; color:var(--ink); border:1px solid var(--line); border-radius:10px }
.styles button:hover { border-color:var(--el-color-primary-light-5) }
.styles [aria-pressed=true] { color:var(--accent); background:var(--tint); border-color:var(--accent); font-weight:600 }
.preview { width:34px; height:25px; border-radius:5px; border:1px solid var(--el-color-primary-light-7); background:linear-gradient(var(--tint) 6px, white 6px); border-left:10px solid var(--accent) }
.preview.light { border-left-color:var(--el-color-primary-light-8) }
.swatches { display:grid; grid-template-columns:repeat(5,1fr); justify-items:center; gap:14px 6px; margin:18px 0 22px }
.swatches button { display:grid; place-items:center; width:36px; height:36px; border-radius:50%; background:var(--swatch); color:white; font-size:20px }
.swatches button[aria-pressed=true] { box-shadow:0 0 0 3px white,0 0 0 5px var(--swatch) }
@media(prefers-reduced-motion:no-preference) {
  .swatches button { transition:transform .16s ease,box-shadow .16s ease }
  .swatches button:hover { transform:translateY(-2px) }
}
.custom { padding-top:16px; border-top:1px solid var(--line); font-weight:550 }
.picker { flex:none; position:relative; width:32px; height:32px; border:1px solid #0001; border-radius:9px; box-shadow:0 0 0 2px white,0 0 0 3px var(--line); margin-left:3px }
.picker input { position:absolute; inset:0; opacity:0; width:100%; height:100%; cursor:pointer }
.hex { width:98px; padding:7px 9px; border:1px solid var(--el-border-color); border-radius:8px; color:var(--ink); font:14px/1.35 monospace; text-align:center; margin-left:auto }
.hex:focus,.picker:focus-within { outline:2px solid var(--accent); outline-offset:2px }
small { display:block; font-size:12px; margin-top:12px; line-height:1.6 }
.error { color:var(--el-color-danger) }
@media(max-width:900px) { .theme-trigger { margin-left:auto } }
@media(max-width:540px) { .theme-trigger { width:36px; padding:0 } .theme-trigger span { display:none } }
</style>
