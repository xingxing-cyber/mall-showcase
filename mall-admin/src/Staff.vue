<template>
  <section class="panel">
    <div class="tools">
      <el-input v-model.trim="keyword" clearable :prefix-icon="Search" placeholder="搜索账号或昵称" @keyup.enter="search" @clear="search" />
      <el-button @click="search">查询</el-button>
      <el-button class="end" @click="matrix=true">角色权限</el-button>
      <el-button type="primary" :icon="Plus" @click="edit()">新增管理员</el-button>
    </div>
    <div class="records" v-loading="loading" role="table" aria-label="管理员列表">
      <div class="record labels" role="row"><span v-for="name in ['管理员','角色','创建时间','状态','操作']" :key="name" role="columnheader">{{ name }}</span></div>
      <div class="record" v-for="row in data.records" :key="row.id" role="row">
        <div class="person" role="cell">
          <el-avatar :src="row.avatar || undefined">{{ (row.nickname || row.username).slice(0,1) }}</el-avatar>
          <div><b>{{ row.nickname }}</b><small>{{ row.username }}</small></div>
        </div>
        <span class="role" role="cell">{{ roles[row.role].name }}</span>
        <small class="created" role="cell">{{ row.created.replace('T',' ').slice(0,16) }}</small>
        <span class="status" role="cell" :class="row.status?'alert':'good'">{{ row.status?'已禁用':'正常' }}</span>
        <div class="actions" role="cell">
          <router-link v-if="row.role==='ADMIN'" to="/profile">个人中心</router-link>
          <el-button v-else type="primary" link @click="edit(row)">角色与状态</el-button>
        </div>
      </div>
    </div>
    <el-empty v-if="!loading && !data.total" :description="failed?'加载失败，请重试':'未找到管理员'" />
    <el-pagination v-if="data.total" background :current-page="page" :page-size="15" :total="data.total" :pager-count="5" layout="total,prev,pager,next" @current-change="load" />
  </section>
  <el-dialog v-model="matrix" title="角色权限" width="min(540px,94vw)">
    <div class="role-info" v-for="role in staffRoles" :key="role.name"><b>{{ role.name }}</b><p>{{ role.description }}</p></div>
    <small>所有岗位都可管理自己的资料和密码。超级管理员为保留账号，不能禁用或改派。</small>
  </el-dialog>
  <el-dialog v-model="show" :title="form.id?'角色与状态':'新增管理员'" @closed="form.password=''" :close-on-click-modal="false" width="min(480px,94vw)">
    <el-form label-position="top" @submit.prevent="save">
      <el-form-item label="登录账号"><el-input v-model.trim="form.username" :disabled="!!form.id" maxlength="20" placeholder="3–20 位字母、数字或下划线" autocomplete="off" /></el-form-item>
      <template v-if="!form.id">
        <el-form-item label="昵称"><el-input v-model.trim="form.nickname" maxlength="50" /></el-form-item>
        <el-form-item label="初始密码"><el-input v-model="form.password" type="password" show-password autocomplete="new-password" placeholder="至少 12 位，最多 72 字节" /></el-form-item>
      </template>
      <el-form-item label="岗位角色"><el-select v-model="form.role"><el-option v-for="code in assignable" :key="code" :label="roles[code].name" :value="code" /></el-select></el-form-item>
      <p class="description">{{ roles[form.role]?.description }}</p>
      <el-form-item v-if="form.id" label="账号状态">
        <el-switch v-model="form.status" :active-value="0" :inactive-value="1" active-text="启用" inactive-text="禁用" />
      </el-form-item>
      <small v-if="form.id">保存后该账号的现有登录会话将立即失效。</small>
    </el-form>
    <template #footer><el-button @click="show=false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
  </el-dialog>
</template>
<script setup>
import { ref } from 'vue'
import { Plus, Search } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { api, confirm } from './api'
import { roles } from './roles'
import { usePage } from './usePage'
const staffRoles = Object.fromEntries(Object.entries(roles).filter(([code])=>code!=='DEMO'))
const assignable = Object.keys(staffRoles).filter(code=>code!=='ADMIN')
const keyword = ref(''), matrix = ref(false), show = ref(false), saving = ref(false), form = ref({})
const { data, loading, failed, page, load, search } = usePage('/admin/staff',()=>({keyword:keyword.value}))
function edit(row) {
  form.value = row ? {...row} : {username:'',nickname:'',password:'',role:'OPS'}
  show.value = true
}
async function save() {
  if (saving.value) return
  const {id,role,status,username,nickname,password} = form.value
  if (!id && (!username || !nickname || password.length<12)) return ElMessage.warning('请填写账号、昵称及至少 12 位的密码')
  if (id && !await confirm(`保存「${username}」的角色与状态，并注销其当前会话？`)) return
  saving.value=true
  try {
    if (id) await api.put('/admin/staff/'+id,{role,status})
    else await api.post('/admin/staff',{username,nickname,password,role})
    show.value=false
    ElMessage.success('已保存管理员')
    if (id) await load()
    else { keyword.value=''; await search() }
  } catch { /* 已提示 */ } finally { saving.value=false }
}
</script>
<style scoped>
.records { --columns:1.5fr 1fr 1.4fr .7fr 88px }
.person { display:flex; align-items:center; gap:12px }
.person .el-avatar { flex:none; color:var(--accent); background:var(--tint) }
.person small { display:block }
.actions a,.role { color:var(--accent) }
.description,.role-info { padding:14px; background:var(--soft); border-radius:12px; margin-bottom:14px; line-height:1.7 }
.role-info p { margin-top:4px; color:var(--muted) }
@media(max-width:1080px){
  .records .record { grid-template-columns:minmax(0,1fr) auto; grid-template-areas:'person status' 'role role' 'created actions' }
  .person { grid-area:person } .role { grid-area:role } .created { grid-area:created }
}
</style>
