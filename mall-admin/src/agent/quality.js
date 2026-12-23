export const percent=(part,total)=>total?`${(part*100/total).toFixed(1)}%`:'—'
export const passed=checks=>checks.filter(c=>c.result==='PASS').length
export const counts=map=>Object.entries(map).sort((a,b)=>b[1]-a[1])
export const failures={STEP_LIMIT:'步数不足',MISSING_searchProducts:'未授权商品搜索',MISSING_calculateOrderPrice:'未授权试算',MISSING_getAvailableCoupons:'未授权查券',MISMATCH:'金额或预算不符'}
export const verdict=(amount,within)=>`¥${amount} · ${within?'预算内':'超预算'}`
export const delta=(a,b)=>{
  if(!a.tasks || !b?.tasks) return ''
  const diff=+(100*(a.completed/a.tasks-b.completed/b.tasks)).toFixed(1)
  return diff===0?'与对照持平':`比对照${diff>0?'高':'低'} ${Math.abs(diff)} 个百分点`
}
