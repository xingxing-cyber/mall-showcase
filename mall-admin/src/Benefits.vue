<template>
  <section class="panel">
    <form class="tools" @submit.prevent="load(1)">
      <el-input v-model.trim="keyword" clearable :prefix-icon="Search" placeholder="搜索买家账号、昵称" @clear="load(1)" />
      <el-button type="primary" native-type="submit">查询</el-button>
      <small>等级根据确认收货后的成长值自动调整，退款后扣回。</small>
    </form>
    <el-table :data="result.records" v-loading="loading" empty-text="没有找到买家">
      <el-table-column label="买家" min-width="180"><template #default="{row}"><b>{{ row.nickname || row.username }}</b><small>{{ auth.demo ? (row.id < 0 ? `示例买家 · ${row.username}` : '我的体验账号') : `${row.username} · #${row.id}` }}</small></template></el-table-column>
      <el-table-column label="会员等级" min-width="130"><template #default="{row}">{{ row.tier.name }}<small>{{ row.tier.percent===100 ? '基础权益' : `全场 ${row.tier.percent/10} 折` }}</small></template></el-table-column>
      <el-table-column prop="growth" label="成长值" min-width="108" />
      <el-table-column prop="points" label="积分余额" min-width="112" />
      <el-table-column label="操作" fixed="right" width="108"><template #default="{row}"><el-button type="primary" link @click="view(row,1)">查看流水</el-button></template></el-table-column>
    </el-table>
    <el-pagination background :page-size="15" :current-page="page" :total="result.total" layout="total,prev,pager,next" @current-change="load" />
  </section>
  <el-drawer v-model="visible" title="积分与成长流水" size="min(530px,100vw)">
    <template v-if="detail">
      <h2>{{ auth.demo ? buyer.nickname : buyer.username }} · {{ detail.tier.name }}</h2>
      <p>积分 {{ detail.account.points }}　成长值 {{ detail.account.growth }}　可用券 {{ detail.couponCount }} 张</p>
      <small>退款会扣回赠分，若积分已使用，负余额由后续入账补足。</small>
      <article v-for="(r,i) in detail.records" :key="i">
        <div><b>{{ r.reason }}</b><small>{{ r.created.replace('T',' ').slice(0,19) }}</small><small v-if="r.orderNo">订单 {{ r.orderNo }}</small></div>
        <div><b>{{ signed(r.pointsDelta) }} 积分</b><small>余额 {{ r.balance }}</small><small v-if="r.growthDelta">成长值 {{ signed(r.growthDelta) }}</small></div>
      </article>
      <el-empty v-if="!detail.total" description="该买家暂无流水" />
      <el-pagination hide-on-single-page background :current-page="historyPage" :page-size="15" :total="detail.total" layout="prev,pager,next" @current-change="view(buyer,$event)" />
    </template>
  </el-drawer>
</template>
<script setup>
import { onMounted,ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { api, useAuth } from './api'
const auth = useAuth()
const keyword=ref(''), result=ref({records:[],total:0}), page=ref(1), loading=ref(false)
const visible=ref(false), buyer=ref(null), detail=ref(null), historyPage=ref(1)
const signed=n=>n>0?'+'+n:n
async function load(pageNo) {
  loading.value=true
  try {
    result.value=await api.get('/admin/users',{params:{keyword:keyword.value,pageNo}})
    page.value=pageNo
  } finally { loading.value=false }
}
async function view(row,pageNo) {
  detail.value=await api.get(`/${auth.demo ? 'demo' : 'admin'}/benefits/${row.id}`,{params:{pageNo}})
  buyer.value=row
  historyPage.value=pageNo
  visible.value=true
}
onMounted(()=>load(1))
</script>
<style scoped>
small { display:block; margin-top:4px }
article { display:flex; justify-content:space-between; padding:16px 0; border-bottom:1px solid var(--line); gap:8px; overflow-wrap:anywhere }
article div:last-child { text-align:right }
p { margin:14px 0 8px }
</style>
