<template>
  <section class="panel">
    <div class="tools">
      <el-input v-model.trim="form.keyword" :prefix-icon="Search" clearable placeholder="搜索登录账号" @keyup.enter="search" @clear="search" />
      <el-select v-model="form.success" clearable placeholder="全部结果" @change="search">
        <el-option label="成功" :value="1" /><el-option label="失败" :value="0" />
      </el-select>
      <el-button @click="search">查询</el-button>
    </div>
    <p>记录商城和后台的登录请求。设备类型根据浏览器信息判断，不记录密码或令牌。</p>
    <div v-loading="loading" class="records" role="table" aria-label="登录记录">
      <div class="record labels" role="row"><span v-for="title in ['登录时间','账号','设备与浏览器','结果']" :key="title" role="columnheader">{{ title }}</span></div>
      <div class="record" role="row" v-for="row in data.records" :key="row.id">
        <time role="cell">{{ row.created.replace('T',' ').slice(0,19) }}</time><b role="cell">{{ row.username }}</b>
        <span role="cell" class="device">{{ row.device }}</span>
        <span role="cell" class="status" :class="row.success?'good':'alert'">{{ row.success?'成功':'失败' }}</span>
      </div>
    </div>
    <el-empty v-if="!loading && !data.total" :description="failed?'加载失败，请重试':'暂无登录记录'" />
    <el-pagination v-if="data.total" background :current-page="page" :page-size="15" :total="data.total" :pager-count="5" layout="total,prev,pager,next" @current-change="load" />
  </section>
</template>
<script setup>
import { ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { usePage } from './usePage'
const form=ref({keyword:''})
const { data,page,failed,loading,search,load }=usePage('/admin/login-events',()=>form.value)
</script>
<style scoped>
.records { --columns:1.4fr 1fr 1.3fr 66px }
p { color:var(--muted); margin-bottom:15px; font-size:13px }
@media(max-width:1080px){
  .records .record { grid-template-columns:minmax(0,1fr) auto; grid-template-areas:'user status' 'time time' 'device device' }
  time { grid-area:time } b { grid-area:user } .device { grid-area:device; color:var(--muted) }
}
</style>
