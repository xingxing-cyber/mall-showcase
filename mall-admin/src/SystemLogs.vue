<template>
  <div class="log-tabs">
    <el-button :type="login?'default':'primary'" @click="router.replace('/logs')">操作日志</el-button>
    <el-button :type="login?'primary':'default'" @click="router.replace('/logs?tab=login')">登录日志</el-button>
  </div>
  <LoginEvents v-if="login" />
  <Logs v-else />
</template>
<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import LoginEvents from './LoginEvents.vue'
import Logs from './Logs.vue'
const router=useRouter(), route=useRoute()
const login=computed(()=>route.query.tab==='login')
</script>
<style scoped>
.log-tabs { margin-bottom:16px }
</style>
