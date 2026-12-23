<template>
  <section class="panel order-panel">
    <div class="tools">
      <el-input v-model.trim="form.keyword" maxlength="64" :prefix-icon="Search" placeholder="输入订单号" clearable @keyup.enter="query" @clear="query" />
      <el-select v-model="form.status" placeholder="全部状态" clearable @change="query">
        <el-option v-for="(status,i) in states" :key="i" :label="status" :value="i" />
      </el-select>
      <el-date-picker v-model="dates" type="daterange" value-format="YYYY-MM-DD" start-placeholder="下单开始日期" end-placeholder="结束日期" range-separator="至" @change="query" />
      <div class="amounts">
        <el-input-number v-model="form.minAmount" aria-label="最低金额" placeholder="最低金额" :min="0" :max="99999999.99" :precision="2" :controls="false" />
        至
        <el-input-number v-model="form.maxAmount" aria-label="最高金额" placeholder="最高金额" :min="0" :max="99999999.99" :precision="2" :controls="false" /> 元
      </div>
      <div class="filter-actions" role="group" aria-label="订单筛选操作">
        <el-button type="primary" @click="query">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <ExportButton v-if="auth.role==='ADMIN'" resource="orders" name="订单" :params="filters" :disabled="loading || !data.total" />
      </div>
    </div>
    <div v-loading="loading" class="records orders" role="table" aria-label="订单列表">
      <div role="row" class="record labels">
        <span v-for="label in ['订单号','下单时间','金额','状态','操作']" :key="label" role="columnheader">{{ label }}</span>
      </div>
      <div v-for="row in data.records" :key="row.id" role="row" class="record">
        <b role="cell" class="number">{{ row.orderNo }}</b>
        <span role="cell" class="time">{{ row.createTime.replace('T',' ').slice(0,19) }}</span>
        <strong role="cell" class="amount">{{ money(row.payAmount) }}</strong>
        <span role="cell" class="status" :class="tones[row.status]">{{ states[row.status] }}</span>
        <div role="cell" class="actions">
          <el-button type="primary" link @click="drawer.view(row)">{{ row.status===1 && auth.role==='ADMIN' ? '查看并发货' : !auth.demo && row.status===6 ? '审核退款' : '查看详情' }}</el-button>
        </div>
      </div>
    </div>
    <el-empty v-if="!loading && !data.total" :description="failed ? '加载失败，请重试' : '暂无符合条件的订单'" :image-size="94" />
    <el-pagination background :pager-count="5" :current-page="page" :total="data.total" @current-change="load" :page-size="15" layout="total,prev,pager,next" />
  </section>
  <OrderDrawer ref="drawer" @changed="load()" />
</template>
<script setup>
import { Search } from '@element-plus/icons-vue'
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { money, useAuth } from './api'
import { states, tones } from './orderStates'
import OrderDrawer from './OrderDrawer.vue'
import ExportButton from './ExportButton.vue'
import { usePage } from './usePage'
const auth = useAuth()
const form = ref({}), dates = ref(null), drawer = ref(null)
const { data, page, filters, loading, failed, search, load } = usePage('/admin/orders', () => ({
  ...form.value, startDate:dates.value?.[0], endDate:dates.value?.[1]
}))
function query() {
  const {minAmount,maxAmount} = form.value
  if (minAmount!=null && maxAmount!=null && minAmount>maxAmount) return ElMessage.warning('最低金额不能高于最高金额')
  search()
}
function reset() { form.value = {}; dates.value = null; search() }
</script>
<style scoped>
.order-panel { container-type: inline-size; }
.tools { display: grid; grid-template-columns: minmax(0,1fr) 120px 286px 268px auto; }
.tools > :deep(.el-input), .tools > :deep(.el-select), .tools :deep(.el-date-editor) { width: 100%; min-width: 0; }
.tools :deep(.el-date-editor) { height: 38px; }
.amounts { display: flex; align-items: center; color: var(--muted); gap: 8px; white-space: nowrap; }
.amounts .el-input-number { flex: 1; min-width: 0; }
.filter-actions { display: flex; justify-self: end; gap: 10px; }
.filter-actions :deep(.el-button + .el-button) { margin-left: 0; }
@container (max-width: 1120px) {
  .tools { grid-template-columns: minmax(0,1fr) 120px minmax(280px,1fr); }
  .amounts { grid-column: span 2; }
}
@container (max-width: 590px) {
  .tools { grid-template-columns: minmax(0,1fr) 108px; }
  .tools :deep(.el-date-editor), .filter-actions { grid-column: 1 / -1; }
  .filter-actions { justify-self: stretch; gap: 8px; }
  .filter-actions :deep(.el-button) { flex: 1 0 auto; padding-inline: 8px; }
}
.orders { --columns: 1.5fr 1.25fr 1fr .62fr 98px; }
.time { color: var(--muted); }
@media (max-width: 1080px) {
  .orders .record { grid-template-columns: minmax(0,1fr) auto; grid-template-areas: 'number status' 'time time' 'price actions'; }
  .number { grid-area: number; }
  .time { grid-area: time; font-size: 13px; }
}
</style>
