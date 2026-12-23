<template>
  <section class="panel">
    <div class="tools">
      <h2>商品分类 <small>{{ rows.length }} 个一级分类</small></h2>
      <el-button v-if="!$demo" class="end" type="primary" :icon="Plus" @click="edit()">新增分类</el-button>
    </div>
    <div v-for="group in rows" :key="group.id" class="group">
      <div class="category">
        <button class="expand" :aria-expanded="!collapsed.has(group.id)" @click="toggle(group.id)">
          <el-icon><ArrowRight /></el-icon><el-icon><FolderOpened /></el-icon>
          <b>{{ group.name }}</b><small>{{ group.children?.length || 0 }}</small>
        </button>
        <small>排序 {{ group.sort }}</small>
        <div v-if="!$demo" class="actions">
          <el-button link type="primary" :icon="Plus" @click="edit(null,group.id)">添加子分类</el-button>
          <el-button link type="primary" @click="edit(group)">编辑</el-button>
          <el-button link type="danger" @click="remove(group)">删除</el-button>
        </div>
      </div>
      <template v-if="!collapsed.has(group.id)">
        <div v-for="row in group.children" :key="row.id" class="category child">
          <span>{{ row.name }}</span><small>排序 {{ row.sort }}</small>
          <div v-if="!$demo" class="actions">
            <el-button link type="primary" @click="edit(row)">编辑</el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </div>
        </div>
        <p v-if="!group.children?.length">暂无子分类</p>
      </template>
    </div>
    <el-empty v-if="!rows.length" description="暂无商品分类" :image-size="94" />
  </section>
  <el-dialog v-model="show" :title="form.id ? '编辑分类' : '新增分类'" width="min(440px,95vw)">
    <el-form label-position="top">
      <el-form-item label="上级分类"><el-select v-model="form.parentId">
        <el-option label="无（一级分类）" :value="0" />
        <el-option v-for="r in rows.filter(r => r.id !== form.id)" :key="r.id" :value="r.id" :label="r.name" />
      </el-select></el-form-item>
      <el-form-item label="分类名称"><el-input v-model.trim="form.name" maxlength="50" /></el-form-item>
      <el-form-item label="排序（越小越靠前）"><el-input-number v-model="form.sort" :precision="0" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="show=false">取消</el-button><el-button type="primary" :disabled="!form.name" :loading="saving" @click="save">保存</el-button></template>
  </el-dialog>
</template>
<script setup>
import { ArrowRight, FolderOpened, Plus } from '@element-plus/icons-vue'
import { ref,onMounted } from 'vue'
import { api,confirm } from './api'
const collapsed = ref(new Set())
function toggle(id) {
  if (collapsed.value.has(id)) collapsed.value.delete(id)
  else collapsed.value.add(id)
}
const rows = ref([]), show = ref(false), form = ref({}), saving = ref(false)
async function load() { rows.value = await api.get('/categories') }
function edit(row, parentId=0) {
  form.value = row ? {id:row.id,name:row.name,sort:row.sort,parentId:row.parentId} : {name:'',sort:0,parentId}
  show.value = true
}
async function save() {
  saving.value = true
  try {
    const {id,...data} = form.value
    if (id) await api.put(`/admin/categories/${id}`, data)
    else await api.post('/admin/categories', data)
    show.value = false
    await load()
  } finally { saving.value = false }
}
async function remove(row) {
  if (!await confirm(`删除分类「${row.name}」？`)) return
  await api.delete(`/admin/categories/${row.id}`)
  await load()
}
onMounted(load)
</script>
<style scoped>
h2 small { font-weight: 400; margin-left: 8px; }
.group { border: 1px solid var(--line); border-radius: 12px; overflow: hidden; }
.group + .group { margin-top: 14px; }
.category { display: grid; grid-template-columns: minmax(0,1fr) 15% 220px; align-items: center; padding: 12px 20px; gap: 12px; background: var(--soft); }
.expand { display: flex; gap: 10px; align-items: center; border: 0; background: none; text-align: left; color: var(--ink); font-size: 15px; cursor: pointer; padding: 0; }
.expand .el-icon:first-child { font-size: 13px; transition: transform .2s; }
.expand[aria-expanded=true] .el-icon:first-child { transform: rotate(90deg); }
.expand .el-icon:nth-child(2) { color: var(--accent); font-size: 20px; }
.expand small { font-size: 12px; border: 1px solid var(--line); border-radius: 7px; min-width: 24px; padding: 1px 6px; text-align: center; background: white; }
.expand b, .child span { overflow-wrap: anywhere; }
.child { background: white; border-top: 1px solid var(--line); padding-block: 9px; }
.child span { margin-left: 52px; }
.child:hover { background: var(--row-hover); }
.actions { justify-self: end; }
.group p { margin: 14px 20px; color: var(--muted); }
@media (max-width: 670px) {
  h2 small { display: none; }
  .category { grid-template-columns: minmax(0,1fr) auto; padding: 12px; gap: 6px; }
  .actions { grid-column: 1/-1; }
  .child { grid-template-columns: minmax(0,1fr) 52px 80px; }
  .child .actions { grid-column: auto; }
  .child span { margin-left: 8px; }
  .expand { gap: 6px; }
}
</style>
