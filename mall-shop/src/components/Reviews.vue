<template>
  <el-card class="reviews" shadow="never">
    <template #header>
      <b>买家评价（{{ summary.total }}）</b>
      <strong v-if="summary.total">{{ summary.average }} / 5 分</strong>
    </template>
    <p v-if="!summary.total" class="no-reviews">还没有评价</p>
    <article v-for="row in records" :key="row.id">
      <b>{{ row.author }}</b> · {{ row.skuName }} · {{ row.createTime.slice(0,10) }}
      <el-rate :model-value="row.rating" disabled />
      <p>{{ row.content }}</p>
      <el-image v-for="(url,i) in row.images" :key="i" :src="url" :preview-src-list="row.images" :initial-index="i" preview-teleported fit="cover" />
      <div v-if="row.reply" class="reply"><b>商家回复</b> · {{ row.repliedAt?.slice(0,10) }}<p>{{ row.reply }}</p></div>
    </article>
    <el-pagination hide-on-single-page layout="prev,pager,next" :total="summary.total" @current-change="load" />
  </el-card>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import request from '@/utils/request'
const props = defineProps({ spuId: Number })
const summary = ref({total:0}), records = ref([])
async function load(pageNo = 1) {
  const data = await request.get(`/products/${props.spuId}/reviews`, { params:{pageNo} })
  summary.value = data.summary
  records.value = data.records
}
onMounted(() => load())
</script>
<style scoped>
.el-image { width:84px; height:84px; border-radius:10px; margin:12px 10px 0 0 }
.reviews { margin-top:20px }
strong { color:var(--accent); float:right }
.no-reviews { color:var(--muted); text-align:center; padding:24px 0; font-size:14px }
article { padding:12px 0; font-size:13px; color:var(--muted); border-bottom:1px solid var(--line) }
.el-rate { display:flex }
.reply { margin-top:12px; padding:14px; border-radius:10px; background:var(--soft,#f5f7fb) }
.reply b { color:var(--accent) }
.reply p { margin-top:6px; font-size:14px }
p { margin:0; color:var(--ink); font-size:15px; white-space:pre-wrap; overflow-wrap:anywhere }
</style>
