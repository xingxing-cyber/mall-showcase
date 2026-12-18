<template>
  <div class="settings-grid">
    <section class="panel" v-loading="storeLoading">
      <h2>商城设置</h2><p class="hint">品牌信息在买家端刷新后生效。运费和支付时限只对新订单生效。</p>
      <el-form v-if="store" label-position="top" @submit.prevent="saveStore">
        <el-form-item label="商城名称"><el-input v-model.trim="store.name" maxlength="24" show-word-limit /></el-form-item>
        <el-form-item label="商城 Logo">
          <div class="logo"><img :src="store.logo || base+'brand.svg'" alt="当前 Logo">
            <div><ImageUpload label="上传 Logo" @pending="uploads+=$event" @uploaded="store.logo=$event" />
              <el-button v-if="store.logo" link @click="store.logo=''">恢复默认图标</el-button></div>
          </div>
        </el-form-item>
        <el-form-item label="每单运费（元）">
          <el-input-number v-model="store.freight" :min="0" :max="999999.99" :precision="2" />
          <small>0 元包邮，运费不参与优惠抵扣。</small>
        </el-form-item>
        <el-form-item label="未支付自动取消（秒）">
          <el-input-number v-model="store.timeoutSeconds" :min="15" :max="86400" :precision="0" :step="60" />
          <small>15 秒至 24 小时，当前约 {{ Math.round(store.timeoutSeconds/6)/10 }} 分钟。</small>
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="saving" :disabled="!!uploads || !store.name || store.freight==null || !store.timeoutSeconds">保存商城设置</el-button>
      </el-form>
      <el-button v-else-if="!storeLoading" @click="loadStore">重新加载商城设置</el-button>
    </section>
    <section class="panel" v-loading="loading">
      <div class="heading"><h2>AI 客服配置</h2><el-tag v-if="saved" :type="saved.enabled?'success':'info'">{{ saved.enabled?'已启用':'已停用' }} · {{ saved.managed?'后台配置':'启动配置' }}</el-tag></div>
      <p class="hint">这里编辑默认对话模型。更换地址或模型 ID 会清空原单价。停用后仍支持本地查单。<router-link to="/ai?tab=models">管理多个模型 →</router-link></p>
      <el-form v-if="saved" label-position="top" @submit.prevent="saveModel">
        <el-form-item label="外部模型"><el-switch v-model="model.enabled" active-text="启用" inactive-text="停用" /></el-form-item>
        <el-form-item label="服务地址">
          <el-input v-model.trim="model.endpoint" placeholder="https://服务商域名" maxlength="512" />
          <small>使用 HTTPS 根地址，可粘贴带 /v1 的地址。不要在地址中填写密钥。</small>
        </el-form-item>
        <el-form-item label="模型 ID"><el-input v-model.trim="model.model" placeholder="服务商提供的模型名称" maxlength="128" /></el-form-item>
        <el-form-item label="API Key">
          <el-input v-model.trim="model.apiKey" type="password" autocomplete="new-password" :placeholder="saved.hasKey?'已配置，留空保留原密钥':'输入模型服务密钥'" />
          <small>密钥不回显，更换服务地址须重新填写。保存即生效。</small>
        </el-form-item>
        <div class="buttons">
          <el-button type="primary" native-type="submit" :loading="running==='save'" :disabled="!!running">保存 AI 配置</el-button>
          <el-button :disabled="!!running || !saved.enabled || dirty" :loading="running==='test'" @click="test">测试连接</el-button>
          <el-button v-if="saved.managed" link :disabled="!!running" @click="restore">恢复启动配置</el-button>
        </div>
        <small v-if="dirty">保存修改后才能测试连接。</small>
      </el-form>
      <el-button v-else-if="!loading" @click="loadModel">重新加载 AI 配置</el-button>
    </section>
  </div>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api, confirm, useAuth } from './api'
import ImageUpload from './ImageUpload.vue'
const base = import.meta.env.BASE_URL, auth = useAuth()
const store=ref(null), uploads=ref(0), saving=ref(false)
const url='/admin/ai-settings', saved=ref(null), model=ref({}), loading=ref(true), running=ref('')
const dirty=computed(()=>!!model.value.apiKey || ['model','enabled','endpoint'].some(k=>model.value[k]!==saved.value?.[k]))
function fill(value) {
  saved.value=value
  model.value={id:value.id,enabled:value.enabled,endpoint:value.endpoint,model:value.model,apiKey:''}
}
const storeLoading=ref(true)
async function loadStore() {
  storeLoading.value=true
  try { store.value=await api.get('/store') } catch { /* 可重试 */ } finally { storeLoading.value=false }
}
async function saveStore() {
  if (saving.value || uploads.value) return
  saving.value=true
  try {
    const result=await api.put('/admin/store',store.value)
    auth.setStore(result)
    store.value={...result}
    ElMessage.success('商城设置已保存')
  } catch { /* 已提示 */ } finally { saving.value=false }
}
async function loadModel() {
  loading.value=true
  try { fill(await api.get(url)) } catch { /* 可重试 */ } finally { loading.value=false }
}
async function saveModel() {
  if (running.value) return
  if (model.value.enabled && !await confirm('启用后，买家咨询及商品查询上下文会发送给所选服务商，可能产生费用。确认保存？')) return
  running.value='save'
  try {
    fill(await api.put(url,model.value))
    ElMessage.success('客服配置已生效')
  } catch { /* 已提示 */ } finally { running.value='' }
}
async function test() {
  if (!await confirm('向已保存的服务发送一条简短测试消息，可能产生少量费用。继续？')) return
  running.value='test'
  try {
    await api.post(url+'/test',{})
    ElMessage.success('连接成功，已收到模型的流式回复')
  } catch { /* 已提示 */ } finally { running.value='' }
}
async function restore() {
  if (!await confirm('恢复 1 号模型的启动配置并设为默认，清除其后台密钥和单价，取消备用。其他模型仍保留。确认继续？')) return
  running.value='restore'
  try { fill(await api.delete(url)); ElMessage.success('已恢复启动配置') }
  catch { /* 已提示 */ } finally { running.value='' }
}
onMounted(()=>{ loadStore(); loadModel() })
</script>
<style scoped>
.hint a { color:var(--accent); white-space:nowrap }
.heading,.logo,.buttons { display:flex; align-items:center; gap:12px }
.heading { justify-content:space-between; flex-wrap:wrap }
.logo img { width:60px; height:60px; object-fit:contain; border-radius:12px }
small { display:block; width:100%; line-height:1.6 }
.buttons { flex-wrap:wrap; margin-bottom:10px }
.buttons .el-button { margin-left:0 }
</style>
