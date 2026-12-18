<template>
  <button class="launcher" aria-label="智能客服" @click="open">
    <el-icon :size="23"><Service /></el-icon><span>智能客服</span>
  </button>
  <el-drawer append-to-body v-model="visible" size="min(490px,100vw)" class="chat-drawer" @close="abort" @opened="scroll(true)">
    <template #header="{ titleId }">
      <h2 :id="titleId"><img :src="brand.logo" alt=""><span>{{ brand.name }}客服</span><small>AI 助手</small></h2>
    </template>
    <div class="chat">
      <div class="bar sessions">
        <el-select v-model="key" filterable placeholder="搜索历史会话" no-data-text="还没有历史对话" :disabled="busy" @change="restore">
          <el-option v-for="s in sessions" :key="s.sessionKey" :value="s.sessionKey" :label="s.title" />
        </el-select>
        <el-button :icon="Plus" :disabled="busy" @click="reset">新对话</el-button>
      </div>
      <div ref="feed" class="feed" role="log" aria-label="客服对话" @scroll="track">
        <el-skeleton v-if="restoring" :rows="5" animated />
        <div v-else-if="!messages.length" class="welcome">
          <div class="avatar"><el-icon :size="32"><Service /></el-icon></div>
          <h3>你好，想了解什么？</h3>
          <p>告诉我你的预算，或从下面的问题开始。</p>
          <button v-for="item in starters" :key="item.text" @click="ask(item.text)">
            <el-icon :size="19"><component :is="item.icon" /></el-icon>{{ item.text }}<el-icon><Right /></el-icon>
          </button>
        </div>
        <template v-else>
          <div v-for="(msg,i) in messages" :key="i" class="message" :class="msg.role">
            <div v-if="msg.role==='user'" class="bubble">{{ msg.content }}</div>
            <template v-else>
              <img :src="brand.logo" alt="客服">
              <div class="reply">
                <div class="bubble">
                  <div v-if="!msg.content" class="waiting">正在查询<i></i><i></i><i></i></div>
                  <p v-else-if="msg.orders?.length">查到以下 {{ msg.orders.length }} 笔订单，点击可查看详情。</p>
                  <p v-else-if="msg.failed">{{ msg.content }}</p>
                  <ChatText v-else :text="msg.content" />
                  <span v-if="stream && i===messages.length-1 && msg.content" class="writing">正在回复…</span>
                  <details v-if="msg.sources?.length" class="sources">
                    <summary>参考资料 · {{ msg.sources.length }} 条</summary>
                    <section v-for="(source,j) in msg.sources" :key="j">
                      <b>{{ source.filename }} · 片段 {{ source.seq }}</b>
                      <ChatText :text="source.content" />
                    </section>
                  </details>
                </div>
                <ChatCards v-if="msg.orders?.length || msg.products?.length" :message="msg" @go="go" />
                <ChatActions v-if="msg.messageId || msg.failed" :message="msg" :last="i===messages.length-1 && messages[i-1]?.role==='user'"
                  :busy="busy" @expand="scroll()" @rated="msg.feedback=$event" @retry="retry" />
              </div>
            </template>
          </div>
          <div v-if="!busy && followUps.length" class="suggestions">
            <button v-for="q in followUps" :key="q" @click="ask(q)">{{ q }} <el-icon><Right /></el-icon></button>
          </div>
        </template>
      </div>
      <div class="bottom">
        <nav aria-label="快捷入口">
          <button @click="go('/orders')"><el-icon><Tickets /></el-icon>我的订单</button>
          <button :disabled="busy" @click="ask('怎么申请退款？')"><el-icon><RefreshLeft /></el-icon>退款售后</button>
          <button @click="go('/coupons?mine=1')"><el-icon><Ticket /></el-icon>我的优惠券</button>
          <button @click="go('/cart')"><el-icon><ShoppingCart /></el-icon>购物车</button>
        </nav>
        <div class="composer">
          <el-input v-model="draft" type="textarea" :rows="2" resize="none" maxlength="500" aria-label="输入问题"
            placeholder="问商品、查订单或咨询售后…" @keydown.enter.exact="enter" />
          <div class="bar">
            <small>{{ draft.length ? `${draft.length} / 500` : 'Enter 发送 · Shift + Enter 换行' }}</small>
            <el-button round v-if="stream" @click="abort">停止</el-button>
            <el-button round v-else type="primary" :icon="Top" :disabled="busy || !draft.trim()" @click="send">发送</el-button>
          </div>
        </div>
      </div>
    </div>
  </el-drawer>
</template>
<script setup>
import { brand } from '@/brand'
import { computed, nextTick, onBeforeUnmount, ref, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { Plus, Right, Service, Tickets, Top, RefreshLeft, Ticket, ShoppingCart, Headset } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'
import { chatStream } from '@/api/chat'
import request from '@/utils/request'
import ChatCards from './chat/ChatCards.vue'
import ChatActions from './chat/ChatActions.vue'
import ChatText from './chat/ChatText.vue'
import { suggestions } from './chat/format'

const user = useUserStore(), router = useRouter()
const visible = ref(false), sessions = ref([]), key = ref(''), messages = ref([])
const restoring = ref(false), feed = ref(null), stream = shallowRef(null), draft = ref('')
const busy = computed(() => restoring.value || !!stream.value)
const followUps = computed(() => suggestions(messages.value))
const starters = [
  { icon:Headset, text:'600 元以内有哪些降噪耳机？' },
  { icon:Tickets, text:'我现在有什么订单？' },
  { icon:RefreshLeft, text:'买了东西不喜欢怎么办？' }
]
let pinned = true, revision = 0
function track() {
  const el=feed.value
  pinned = el.scrollHeight-el.clientHeight-el.scrollTop < 55
}
function scroll(force=false) {
  if (force) pinned=true
  nextTick(() => { if (pinned && feed.value) feed.value.scrollTop = feed.value.scrollHeight })
}
async function refresh() {
  const id=++revision
  const data=await request.get('/ai/sessions')
  if (id===revision) sessions.value=data
}
function open() {
  if (!user.isLoggedIn) return router.push({ name:'login', query:{redirect:router.currentRoute.value.fullPath} })
  visible.value = true
  refresh().catch(() => { visible.value = false })
  if (key.value && !busy.value && !messages.value.at(-1)?.failed) restore()
}
function go(to) { visible.value=false; router.push(to) }
function reset() { key.value=''; messages.value=[]; draft.value='' }
async function restore() {
  restoring.value = true
  try { messages.value = await request.get(`/ai/sessions/${key.value}/messages`); scroll(true) }
  catch { reset() } finally { restoring.value = false }
}
function abort() { stream.value?.abort() }
onBeforeUnmount(abort)
function enter(e) { if (!e.isComposing) { e.preventDefault(); send() } }
function send() {
  const text=draft.value.trim()
  if (!text || busy.value) return
  draft.value=''
  ask(text)
}
function retry() {
  if (busy.value) return
  const question=messages.value.at(-2)?.content
  if (!question) return
  if (messages.value.at(-1).failed) messages.value.splice(-2)
  if (draft.value.trim()===question) draft.value=''
  ask(question)
}
async function ask(message) {
  if (busy.value) return
  messages.value.push({role:'user',content:message},{role:'assistant',content:''})
  const reply = messages.value.at(-1)
  scroll(true)
  stream.value = new AbortController()
  try {
    key.value = await chatStream({sessionKey:key.value,message}, user.token, stream.value.signal, text => {
      reply.content += text
      scroll()
    }, sources => { reply.sources=sources }, meta => Object.assign(reply,meta))
    refresh().catch(() => {})
  } catch (e) {
    reply.failed=true
    reply.content = e.name === 'AbortError' ? '已停止回复' : e.message
    if (!draft.value) draft.value = message
  } finally { stream.value = null; scroll() }
}
</script>
<style scoped>
.launcher { position:fixed; right:24px; bottom:26px; z-index:50; display:flex; align-items:center; gap:8px; background:var(--accent); color:white; padding:13px 19px; border-radius:28px; font-size:15px; font-weight:600; box-shadow:0 6px 22px #1d4ae335; transition:transform .2s }
.launcher:hover { transform:translateY(-3px) }
:global(.chat-drawer .el-drawer__header) { margin-bottom:0; padding:18px 20px 14px }
:global(.chat-drawer .el-drawer__body) { min-height:0; padding:0; overflow:hidden }
h2,.bar,.welcome button,nav,nav button,.suggestions button,.waiting { display:flex; align-items:center; gap:10px }
h2 { font-size:18px; color:var(--ink); min-width:0 }
h2 img { width:32px; height:32px; object-fit:contain; flex:none }
h2 span { white-space:nowrap; overflow:hidden; text-overflow:ellipsis }
h2 small { color:var(--accent); background:var(--tint); border-radius:6px; font-size:12px; padding:3px 7px; flex:none }
.chat { height:100%; display:flex; flex-direction:column; color:var(--ink); font-size:14px }
.bar { justify-content:space-between }
.sessions { padding:0 20px 16px; border-bottom:1px solid var(--line) }
.sessions .el-select { flex:1; min-width:0 }
.feed { flex:1; min-height:0; overflow-y:auto; overscroll-behavior:contain; padding:20px; background:linear-gradient(160deg,var(--tint),transparent 260px),var(--soft) }
.welcome { padding:clamp(8px,5vh,54px) 6px 0 }
.avatar { display:grid; place-items:center; color:white; background:linear-gradient(135deg,#7297ff,var(--accent)); border-radius:18px 18px 18px 5px; width:56px; height:56px; box-shadow:0 6px 16px #2856f622 }
h3 { font-size:24px; margin:17px 0 6px }
.welcome p { color:var(--muted); line-height:1.8; margin-bottom:22px }
.welcome button,.suggestions button { background:white; border:1px solid var(--line); border-radius:14px; padding:14px; transition:transform .18s,border-color .18s; text-align:left }
.welcome button { width:100%; margin-top:10px }
.welcome button .el-icon:first-child { color:var(--accent) }
.welcome button .el-icon:last-child { margin-left:auto; color:var(--muted) }
.welcome button:hover,.suggestions button:hover { color:var(--accent); border-color:var(--el-color-primary-light-5); transform:translateY(-2px) }
.message { display:flex; gap:10px; margin-bottom:18px; align-items:flex-start; animation:appear .23s ease-out }
.message img { width:27px; height:27px; object-fit:contain; margin-top:4px }
.reply { min-width:0; max-width:calc(100% - 37px) }
.bubble { border-radius:4px 16px 16px; padding:12px 15px; background:white; box-shadow:0 2px 7px #1e325708; line-height:1.75; overflow-wrap:anywhere }
.user { justify-content:flex-end }
.user .bubble { max-width:88%; color:white; background:var(--accent); border-radius:16px 4px 16px 16px; white-space:pre-wrap }
.sources { margin-top:12px; padding-top:10px; border-top:1px solid var(--line); font-size:13px }
.sources summary { color:var(--accent); cursor:pointer; font-weight:600 }
.sources section { margin-top:10px; padding-left:10px; border-left:2px solid var(--el-color-primary-light-5); animation:appear .2s ease }
.sources b { font-size:12px; color:var(--muted); display:block; margin-bottom:5px }
.waiting,.writing { color:var(--muted); font-size:13px; gap:4px }
.waiting i { width:5px; height:5px; background:var(--accent); border-radius:50%; animation:pulse 1.2s infinite }
.waiting i:nth-child(2) { animation-delay:.15s }
.waiting i:last-child { animation-delay:.3s }
.suggestions { margin-left:37px; display:grid; justify-items:start; gap:7px }
.suggestions button { color:var(--accent); padding:7px 12px; font-size:13px; border-radius:18px }
.bottom { padding:12px 18px max(16px,env(safe-area-inset-bottom)); border-top:1px solid var(--line) }
nav { overflow-x:auto; padding-bottom:10px; gap:14px; scrollbar-width:thin }
nav button { gap:4px; font-size:13px; white-space:nowrap; padding:3px 0 }
nav .el-icon,nav button:hover { color:var(--accent) }
button:disabled { opacity:.6; cursor:not-allowed }
.composer { border:1px solid var(--el-border-color); border-radius:18px; padding:12px 14px; transition:border-color .2s,box-shadow .2s }
.composer:focus-within { border-color:var(--accent); box-shadow:0 0 0 3px var(--tint) }
.composer :deep(.el-textarea__inner) { box-shadow:none; padding:0 }
.composer .bar { margin-top:8px }
.composer small { color:var(--muted); font-size:12px }
@keyframes appear { from { opacity:0; transform:translateY(5px) } }
@keyframes pulse { 0%,100% {opacity:.25} 50% {opacity:1; transform:translateY(-3px)} }
@media (max-width:1020px) {
  .launcher { position:static; background:none; color:var(--accent); box-shadow:none; padding:0 }
  .launcher span { display:none }
}
@media (max-width:440px) {
  .feed,.bottom,.sessions { padding-inline:12px }
  .bubble { padding:11px 12px }
  .composer small { font-size:11px }
  .welcome { padding-inline:0 }
  nav { gap:10px }
}
@media (prefers-reduced-motion:reduce) { .waiting i { animation:none } }
</style>
