<template>
  <section class="panel">
    <div class="tools">
      <el-input v-model.trim="form.keyword" clearable :prefix-icon="Search" placeholder="商品、评价内容或用户名" @keyup.enter="search" @clear="search" />
      <el-select v-model="form.rating" clearable placeholder="全部星级" @change="search">
        <el-option v-for="n in 5" :key="n" :label="`${n} 星`" :value="n" />
      </el-select>
      <el-select v-model="form.state" aria-label="评价状态" @change="search">
        <el-option v-for="(name,value) in states" :key="value" :value="value" :label="name" />
      </el-select>
      <el-button @click="search">查询</el-button>
    </div>
    <div v-loading="loading">
      <article v-for="row in data.records" :key="row.id">
        <div class="header">
          <b>{{ row.productName }}</b><small>{{ row.skuName }}</small>
          <span class="status" :class="row.hidden?'':row.reply?'good':'pending'">{{ row.hidden?'已隐藏':row.reply?'已回复':'待回复' }}</span>
        </div>
        <div class="author"><el-rate :model-value="row.rating" disabled size="small" />{{ row.username }} · {{ row.createTime.replace('T',' ').slice(0,16) }}</div>
        <p>{{ row.content }}</p>
        <el-image v-for="(url,i) in row.images" :key="url+i" :src="url" :preview-src-list="row.images" :initial-index="i" preview-teleported fit="cover" />
        <p v-if="row.reply" class="reply"><b>商家回复：</b>{{ row.reply }}</p>
        <div class="actions">
          <el-button link type="primary" @click="edit(row)">{{ row.reply?'编辑回复':'回复评价' }}</el-button>
          <el-button link :type="row.hidden?'primary':'danger'" :disabled="saving" @click="toggle(row)">{{ row.hidden?'恢复展示':'隐藏评价' }}</el-button>
        </div>
      </article>
    </div>
    <el-empty v-if="!loading && !data.total" :description="failed?'加载失败，请重试':'暂无符合条件的评价'" />
    <el-pagination v-if="data.total" background :pager-count="5" :page-size="15" :total="data.total" :current-page="page" layout="total,prev,pager,next" @current-change="load" />
  </section>
  <el-dialog v-model="show" title="商家回复" width="min(500px,94vw)" :close-on-click-modal="false">
    <p class="quote">{{ current?.content }}</p>
    <el-input v-model="reply" type="textarea" :rows="5" maxlength="500" show-word-limit placeholder="输入对买家公开的回复" />
    <template #footer>
      <el-button @click="show=false">取消</el-button>
      <el-button type="primary" :loading="saving" :disabled="!reply.trim()" @click="update(current,'reply',{reply:reply.trim()})">保存回复</el-button>
    </template>
  </el-dialog>
</template>
<script setup>
import { ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api, confirm } from './api'
import { usePage } from './usePage'
const states = {all:'全部评价',pending:'待回复',visible:'展示中',hidden:'已隐藏'}
const form = ref({keyword:'',state:'all'})
const { data, page, loading, failed, search, load } = usePage('/admin/reviews',()=>form.value)
const current = ref(null), reply = ref(''), show = ref(false), saving = ref(false)
function edit(row) {
  current.value = row
  reply.value = row.reply || ''
  show.value = true
}
async function toggle(row) {
  if (await confirm(row.hidden?'恢复展示后，评价将重新计入商品评分。':'隐藏后，评价和回复将不再公开，也不计入评分。仅用于违规内容，确认隐藏？')) {
    await update(row,'visibility',{hidden:!row.hidden})
  }
}
async function update(row,action,payload) {
  saving.value = true
  try {
    await api.put(`/admin/reviews/${row.id}/${action}`,payload)
    show.value = false
    ElMessage.success('评价已更新')
    await load()
  } catch { /* 已提示 */ } finally { saving.value = false }
}
</script>
<style scoped>
article { padding-block:18px; border-top:1px solid var(--line); overflow-wrap:anywhere }
.header,.author { display:flex; align-items:center; flex-wrap:wrap; gap:8px 14px }
.header .status { margin-left:auto }
.author { color:var(--muted); margin:7px 0; font-size:13px }
p { white-space:pre-wrap; overflow-wrap:anywhere; line-height:1.75 }
.el-image { width:72px; height:72px; border-radius:10px; margin:10px 10px 0 0 }
.reply,.quote { margin-top:12px; padding:12px; background:var(--soft); border-radius:10px }
.quote { margin:0 0 16px; max-height:24vh; overflow:auto }
.actions { text-align:right; margin-top:10px }
</style>
