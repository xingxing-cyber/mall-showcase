import { onMounted, ref } from 'vue'
import { api } from './api'

// 翻页、操作后刷新和导出都沿用最后一次查询条件，不带入尚未提交的输入。
export function usePage(url, params) {
  const data = ref({ records:[], total:0 }), page = ref(1), loading = ref(false)
  const selected = ref([]), filters = ref({}), failed = ref(false)
  let latest = 0
  async function load(pageNo = page.value) {
    const current = ++latest
    loading.value = true
    failed.value = false
    selected.value = []
    try {
      const result = await api.get(url, {params:{...filters.value,pageNo}})
      if (current !== latest) return
      if (pageNo>1 && !result.records.length) return load(1)
      data.value = result
      page.value = pageNo
    } catch {
      if (current === latest) {
        data.value = {records:[],total:0}
        failed.value = true
      }
    } finally { if (current === latest) loading.value = false }
  }
  function search() {
    filters.value = {...params()}
    return load(1)
  }
  onMounted(search)
  return { data, page, loading, selected, failed, filters, load, search }
}
