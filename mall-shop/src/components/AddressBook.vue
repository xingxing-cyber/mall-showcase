<template>
  <el-card shadow="never" v-loading="loading">
    <template #header><div class="row">地址簿 · {{ rows.length }}<el-button v-if="!demo" type="primary" @click="form={}">新增地址</el-button></div></template>
    <el-empty v-if="!rows.length && !loading" description="还没有收货地址" />
    <article v-for="a in rows" :key="a.id" class="row">
      <div><b>{{ a.receiver }}　{{ a.phone }}</b> <el-tag v-if="a.isDefault" size="small">默认</el-tag>
        <p>{{ a.province }} {{ a.city }} {{ a.district }} {{ a.detail }}</p>
      </div>
      <div v-if="!demo">
        <el-button v-if="!a.isDefault" link type="primary" @click="setDefault(a.id)">设为默认</el-button>
        <el-button link type="primary" @click="form={...a}">编辑</el-button>
        <el-popconfirm title="确认删除这个地址？" @confirm="remove(a.id)"><template #reference><el-button link type="danger">删除</el-button></template></el-popconfirm>
      </div>
    </article>
    <el-dialog :model-value="!!form" @close="form=null" :title="form?.id ? '编辑地址' : '新增地址'" width="min(510px,94vw)">
      <el-form v-if="form" label-position="top" @submit.prevent="save">
        <el-form-item v-for="(label,key) in labels" :key="key" :label="label" required>
          <el-input v-model.trim="form[key]" :maxlength="key==='detail'?255:50" />
        </el-form-item>
      </el-form>
      <template #footer><el-button type="primary" :loading="saving" @click="save">保存地址</el-button></template>
    </el-dialog>
  </el-card>
</template>
<script setup>
import { demo } from '@/demo'
import { ref,onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
const labels = { receiver:'收货人', phone:'手机', province:'省份', city:'城市', district:'区县', detail:'详细地址' }
const rows = ref([]), loading = ref(true), form = ref(null), saving = ref(false)
async function load() {
  loading.value = true
  try { rows.value = await request.get('/addresses') } finally { loading.value = false }
}
onMounted(load)
async function setDefault(id) {
  await request.put(`/addresses/${id}/default`)
  await load()
}
async function remove(id) {
  await request.delete(`/addresses/${id}`)
  await load()
}
async function save() {
  const data = Object.fromEntries(Object.keys(labels).map(key => [key,form.value[key]]))
  if (Object.values(data).some(v => !v)) return ElMessage.warning('请完整填写收货信息')
  saving.value = true
  try {
    if (form.value.id) await request.put(`/addresses/${form.value.id}`, data)
    else await request.post('/addresses',data)
    form.value = null
    await load()
  } catch { /* 已提示 */ } finally { saving.value = false }
}
</script>
<style scoped>
.row { display:flex; align-items:center; justify-content:space-between; gap:12px; flex-wrap:wrap; overflow-wrap:anywhere }
article + article { margin-top:18px; border-top:1px solid var(--line); padding-top:18px }
p { font-size:14px; color:var(--muted); margin-top:6px }
.el-form { display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:0 12px }
.el-form-item:last-child { grid-column:1/-1 }
</style>
