<template>
  <div class="sidebar" :class="{ compact }">
    <div class="nav-head">
      <router-link class="brand" :to="auth.home" :aria-label="auth.store.name" :title="auth.store.name" @click="emit('navigate')">
        <img v-if="auth.store.logo" :src="auth.store.logo" alt="">
        <svg v-else viewBox="0 0 44 44" fill="none" aria-hidden="true">
          <path fill="currentColor" d="M4 16a6 6 0 0 1 6-5h24a6 6 0 0 1 6 5l2 19a6 6 0 0 1-6 7H8a6 6 0 0 1-6-7z"/>
          <path d="M13 13C13 -1 31 -1 31 13" stroke="currentColor" stroke-width="4"/>
          <path d="M13 23c1.5 12 16.5 12 18 0" stroke="var(--nav-active)" stroke-width="3.6" stroke-linecap="round"/>
        </svg>
        <span class="caption">{{ auth.store.name }}</span>
      </router-link>
      <button v-if="mobile" aria-label="关闭导航" @click="emit('navigate')"><el-icon><Close /></el-icon></button>
    </div>
    <nav ref="nav" aria-label="运营导航">
      <div v-for="group in menu" :key="group.id" class="group" :class="{ current: group.id===route.meta.groupId }">
        <button :id="'group-'+group.id" :ref="el => triggers[group.id] = el" class="group-button"
                :title="compact ? group.name : undefined"
                :aria-label="group.name + (group.total ? `，${group.total} 项待办` : '')"
                :aria-haspopup="compact ? 'menu' : undefined"
                :aria-expanded="compact ? undefined : opened === group.id"
                :aria-controls="compact ? undefined : 'nav-'+group.id" @click="!compact && toggle(group.id)">
          <el-icon><component :is="group.icon" /></el-icon>
          <span class="caption group-info">
            <span class="group-name">{{ group.name }}</span>
            <span v-if="group.total" class="badge" :aria-hidden="opened === group.id" title="待处理合计">{{ formatCount(group.total) }}</span>
            <el-icon class="arrow"><ArrowRight /></el-icon>
          </span>
          <span v-if="group.total" class="dot"></span>
        </button>
        <!-- 两种宽度共用同一按钮，收起时把浮层挂到原图标上，不替换正在过渡的节点。 -->
        <el-dropdown v-if="compact && triggers[group.id]" virtual-triggering :persistent="false" :virtual-ref="triggers[group.id]" :id="'group-'+group.id"
                     trigger="click" placement="right-start" @command="router.push($event)">
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item v-for="item in group.items" :key="item.path" :command="item.path">
                <span class="floating-item" :class="{ selected: route.path===item.path }">{{ item.name }}</span>
                <span v-if="item.count" class="badge" :title="item.task">{{ formatCount(item.count) }}</span>
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
        <div :id="'nav-'+group.id" class="submenu" :aria-hidden="compact || opened !== group.id" :inert="compact || opened !== group.id"
             @transitionend.self="!compact && opened === group.id && revealGroup('smooth')">
          <div class="links">
            <router-link v-for="item in group.items" :key="item.path" :to="item.path" @click="emit('navigate')">
              {{ item.name }}
              <span v-if="item.count" class="badge" :title="`${item.task} ${item.count} 笔`" :aria-label="`${item.task} ${item.count} 笔`">{{ formatCount(item.count) }}</span>
            </router-link>
          </div>
        </div>
      </div>
    </nav>
    <div class="account">
      <router-link :to="auth.demo ? auth.home : '/profile'" class="caption identity" :inert="compact" :aria-hidden="compact" @click="emit('navigate')">
        <img v-if="auth.user.avatar" :src="auth.user.avatar" alt=""><el-icon v-else><User /></el-icon>
        <span :title="auth.user.nickname">{{ auth.user.nickname || auth.user.username }}</span>
      </router-link>
      <button aria-label="退出登录" title="退出登录" @click="emit('logout')"><el-icon><SwitchButton /></el-icon></button>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, shallowReactive, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, Close, SwitchButton, User } from '@element-plus/icons-vue'
import { groups } from './navigation'
import { useAuth } from './api'
import { allowed } from './roles'
const auth = useAuth()

const props = defineProps({ mobile: Boolean, compact: Boolean, counts: { type: Object, required: true } })
const emit = defineEmits(['logout', 'navigate'])
const route = useRoute(), router = useRouter()
const formatCount = n => n > 99 ? '99+' : n
const menu = computed(() => groups.map(group => {
  const items = group.items.filter(item => allowed(auth.role,item.path)).map(item => ({ ...item, count: item.task ? props.counts[item.props.mode] || 0 : 0 }))
  return { ...group, items, total: items.reduce((sum, item) => sum + item.count, 0) }
}).filter(group=>group.items.length))

const key = 'ops-nav-open'
const nav = ref(null)
const triggers = shallowReactive({})
// 每次只展开一个分组。刷新恢复原页的展开状态，跨页或深链接直接定位目标分组。
const [savedPath, savedGroup] = (localStorage.getItem(key) || '').split(':')
const opened = ref(savedPath === route.path && (savedGroup === '' || menu.value.some(g => g.id === savedGroup))
  ? savedGroup : route.meta.groupId)
function setOpen(id) {
  opened.value = id
  localStorage.setItem(key, `${route.path}:${id}`)
}
function toggle(id) {
  setOpen(opened.value === id ? '' : id)
}
watch(() => route.path, () => setOpen(route.meta.groupId))
watch(() => props.compact, compact => {
  if (!compact) setOpen(route.meta.groupId)
})
// 展开完成后只滚动侧栏，避免切换分组时带动整个页面。
function revealGroup(behavior) {
  const container = nav.value
  const group = container?.querySelector(`[id="nav-${opened.value}"]`)?.parentElement
  if (!group) return
  const bounds = container.getBoundingClientRect()
  const { top, bottom } = group.getBoundingClientRect()
  const offset = top < bounds.top ? top - bounds.top : Math.max(0, bottom - bounds.bottom)
  if (offset) container.scrollBy({ top: offset, behavior })
}
watch([opened, () => props.compact], async ([id, compact], [, wasCompact]) => {
  if (compact || !id) return
  // 子菜单始终挂载；仅首次渲染和减少动态效果时没有 transitionend。
  if (wasCompact !== undefined && !window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
  await nextTick()
  revealGroup('auto')
}, { immediate: true })
</script>

<style scoped>
.sidebar {
  --nav-emphasis:var(--accent); --nav-active:white;
  display:flex; flex-direction:column; height:100%; background:var(--nav-background, white); color:#465570; padding:0 14px;
}
:root[data-ops-theme="vivid"] .sidebar {
  --ink:white; --muted:#ffffffde; --line:#ffffff30; --soft:#ffffff1a; --tint:#ffffff26;
  --nav-emphasis:white; --nav-active:var(--accent);
  color:#ffffffe6;
}
.nav-head,.brand,.account,.identity,.account button,.group-button,.group-info,.links a { display:flex; align-items:center; gap:12px }
.nav-head { justify-content:space-between }
.nav-head button { padding:8px; font-size:20px; display:flex }
.brand { color:var(--ink); min-width:0; overflow:hidden; height:76px; padding:0 12px; font-size:21px; font-weight:750; letter-spacing:-.7px; white-space:nowrap }
.brand .caption,.identity span { overflow:hidden; text-overflow:ellipsis }
.brand img { object-fit:contain }
.brand img,.brand svg { flex:none; color:var(--nav-emphasis); width:36px; height:36px }
nav { --slide:240ms cubic-bezier(.25,.8,.25,1); flex:1; min-height:0; overflow-y:auto; overflow-x:hidden; overflow-anchor:none; scrollbar-width:thin; padding:14px 0; border-top:1px solid var(--line) }
.group + .group { margin-top:6px }
button { background:none; border:none; cursor:pointer; color:inherit; font-size:inherit }
button:focus-visible, a:focus-visible { outline-color:var(--nav-emphasis); outline-offset:-3px }
.group-button { position:relative; overflow:hidden; width:100%; padding:0 14px; height:44px; border-radius:11px; font-size:15px; font-weight:550; white-space:nowrap; gap:11px; transition:background-color .18s ease, color .18s ease }
.group-button:hover,.account button:hover,.links a:hover { color:var(--nav-emphasis); background:var(--soft) }
.current .group-button,.selected { color:var(--nav-emphasis, var(--accent)); font-weight:650 }
.current .group-button[aria-expanded=false],.compact .current .group-button { background:var(--tint) }
.group-button .el-icon,.account button { font-size:20px }
.group-button > .el-icon { flex:none }
.group-info { flex:1 0 auto; gap:6px }
.group-name { margin-right:auto }
.group-button .arrow { font-size:13px; transition:transform var(--slide) }
.group-button[aria-expanded=true] .arrow { transform:rotate(90deg) }
.group-button .badge { transition:opacity .15s ease, transform .15s ease }
.group-button[aria-expanded=true] .badge { opacity:0; transform:scale(.85) }
.submenu { display:grid; grid-template-rows:0fr; transition:grid-template-rows var(--slide) }
.submenu[aria-hidden=false] { grid-template-rows:1fr }
.links { min-height:0; overflow:hidden; margin-left:24px; border-left:1px solid var(--line); padding-left:8px;
  opacity:0; transform:translateY(-4px); transition:opacity .13s ease, transform var(--slide) }
.submenu[aria-hidden=false] .links { opacity:1; transform:translateY(0); transition:opacity .18s ease .035s, transform var(--slide) }
.links a { justify-content:space-between; padding:0 13px; height:38px; margin:2px 0; border-radius:9px; font-size:14px; white-space:nowrap }
.links a.router-link-exact-active { color:var(--nav-active); background:var(--nav-emphasis); font-weight:650 }
.badge { padding:0 6px; min-width:20px; background:#ffedeb; color:#bb3939; border-radius:10px; font:600 12px/20px Arial,sans-serif; text-align:center }
.dot { opacity:0; position:absolute; right:8px; top:7px; width:8px; height:8px; background:#e34d54; border-radius:50%; box-shadow:0 0 0 2px white }
.floating-item { min-width:92px; line-height:30px }
.account { position:relative; overflow:hidden; flex:none; border-top:1px solid var(--line); padding:18px 10px; color:var(--ink); font-weight:600 }
.identity { width:calc(100% - 64px); position:absolute; left:10px; white-space:nowrap }
.identity img { object-fit:cover }
.identity img,.identity > .el-icon { flex:none; width:34px; height:34px; font-size:18px; border-radius:50%; color:var(--nav-emphasis); background:var(--tint) }
.account button { margin-left:auto; padding:8px; border-radius:9px; color:var(--muted) }
.compact .el-dropdown { position:absolute }
.compact .brand,.compact .account { padding-inline:6px }
.compact .caption { opacity:0; transform:translateX(-6px); pointer-events:none }
.compact .dot { opacity:1 }
@media (min-width:901px) and (prefers-reduced-motion:no-preference) {
  .brand,.account { transition:padding-inline var(--rail-motion) }
  .caption { transition:opacity 140ms ease 120ms, transform var(--rail-motion) }
  .compact .caption { transition:opacity 95ms ease, transform 140ms ease }
  .dot { transition:opacity 100ms ease }
  .compact .dot { transition-delay:150ms }
}
@media(max-height:740px){ .brand { height:62px } nav { padding:8px 0 } .account { padding-block:10px } }
@media (prefers-reduced-motion: reduce) {
  .group-button, .group-button .arrow, .group-button .badge, .submenu, .submenu .links, .submenu[aria-hidden=false] .links { transition:none }
}
</style>
