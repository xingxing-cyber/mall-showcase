<template>
  <div class="settings-grid">
    <section class="panel">
      <h2>个人资料</h2><p class="hint">{{ auth.user.username }} · {{ roles[auth.role].name }}</p>
      <div class="photo">
        <el-avatar :size="66" :src="profile.avatar || undefined">{{ (profile.nickname || auth.user.username).slice(0,1) }}</el-avatar>
        <div><ImageUpload label="上传头像" @pending="uploads+=$event" @uploaded="profile.avatar=$event" />
          <el-button v-if="profile.avatar" link @click="profile.avatar=''">移除头像</el-button></div>
      </div>
      <el-form label-position="top" @submit.prevent="saveProfile">
        <el-form-item label="昵称"><el-input v-model.trim="profile.nickname" maxlength="50" show-word-limit /></el-form-item>
        <el-button type="primary" native-type="submit" :disabled="!!uploads || !profile.nickname" :loading="saving">保存资料</el-button>
      </el-form>
    </section>
    <section class="panel">
      <h2>修改密码</h2><p class="hint">至少 12 位，最多 72 字节。修改后需重新登录。</p>
      <el-form label-position="top" @submit.prevent="changePassword">
        <el-form-item label="当前密码"><el-input v-model="password.currentPassword" type="password" autocomplete="current-password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="password.newPassword" type="password" autocomplete="new-password" show-password /></el-form-item>
        <el-form-item label="确认新密码"><el-input v-model="repeat" type="password" autocomplete="new-password" show-password /></el-form-item>
        <el-button type="primary" native-type="submit" :loading="changing" :disabled="!password.currentPassword || !repeat">修改密码</el-button>
      </el-form>
    </section>
  </div>
</template>
<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { api, useAuth } from './api'
import { roles } from './roles'
import ImageUpload from './ImageUpload.vue'
const auth = useAuth()
const profile = ref({nickname:auth.user.nickname,avatar:auth.user.avatar || ''})
const password = ref({currentPassword:'',newPassword:''}), repeat = ref('')
const uploads=ref(0), saving=ref(false), changing=ref(false)
async function saveProfile() {
  if (saving.value || uploads.value || !profile.value.nickname) return
  saving.value=true
  try {
    await api.put('/user/profile',profile.value)
    await auth.refresh()
    ElMessage.success('已保存资料')
  } catch { /* 已提示 */ } finally { saving.value=false }
}
async function changePassword() {
  if (changing.value) return
  if (password.value.newPassword.length<12) return ElMessage.warning('新密码至少 12 位')
  if (repeat.value!==password.value.newPassword) return ElMessage.warning('两次输入的新密码不一致')
  changing.value=true
  try {
    await api.put('/user/password',password.value)
    auth.reset()
    ElMessage.success('密码已更新，请重新登录')
  } catch { /* 已提示 */ } finally { changing.value=false }
}
</script>
<style scoped>
.photo { display:flex; align-items:center; gap:18px; margin-bottom:24px }
.el-avatar { flex:none; background:var(--tint); color:var(--accent); font-size:22px }
</style>
