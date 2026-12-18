import { reactive } from 'vue'

export const brand = reactive({name:'优选商城',logo:'/brand.svg'})
export async function loadBrand() {
  try {
    const result=await fetch('/api/store').then(response=>response.json())
    if (result.code!==0) return
    brand.name=result.data.name
    brand.logo=result.data.logo || '/brand.svg'
    document.title=brand.name
    const icon=document.querySelector('link[rel="icon"]')
    if (icon) icon.href=brand.logo
  } catch { /* 保留默认品牌，不阻断商城访问 */ }
}
