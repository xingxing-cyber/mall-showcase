// Model text and tool arguments never become actionable. Only an authenticated plan response may supply lines.
const states = new Set(['PENDING','ADDED','DECLINED','EXPIRED','REPLACED','REVOKED','CHANGED','STOCK_CHANGED'])
const positive = n => Number.isSafeInteger(n) && n>0
export function safeCartPlan(value) {
  if (!value) return
  const {id,state,expiresAt,items}=value
  if (!positive(id) || !positive(expiresAt) || !states.has(state) || !Array.isArray(items) || !items.length || items.length>10) return
  const ids=new Set(), lines=[]
  for (const item of items) {
    if (!item) return
    const {skuId,spuId,name,skuName,quantity,unitPrice}=item
    if (!positive(spuId) || !positive(skuId) || ids.has(skuId) || typeof name!=='string' || typeof skuName!=='string' ||
        !positive(quantity) || quantity>99 || !Number.isFinite(unitPrice) || unitPrice<=0) return
    ids.add(skuId)
    lines.push({skuId,spuId,name,skuName,quantity,unitPrice})
  }
  return {id,state,expiresAt,items:lines}
}

export function acceptPlan(messages,reply) {
  if (!reply.cartPlan) return
  for (const m of messages) {
    if (m===reply || !m.cartPlan) continue
    if (m.cartPlan.id===reply.cartPlan.id) {
      // A follow-up relocates the original decision instead of offering a second confirmation.
      delete m.cartPlan
      m.planMoved=true
    } else if (m.cartPlan.state==='PENDING' && reply.agent?.reason==='DONE') {
      m.cartPlan.state='REPLACED'
    }
  }
}
