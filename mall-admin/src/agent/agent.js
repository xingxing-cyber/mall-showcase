export const avatars = {shop:'🛍️', support:'🎧', gift:'🎁', chart:'📊'}
export const url = '/admin/agents'

export function newDraft(center, template = '') {
  const draft = {
    name:'', description:'', avatar:'shop', prompt:'', modelRef:center.models[0]?.ref ?? null,
    indexId:null, tools:[], maxSteps:6, maxTokens:2048, timeoutSeconds:30
  }
  if (template === 'shop') {
    Object.assign(draft, {name:'小优 · 智能导购',description:'了解预算和使用场景，推荐有货的商品。',
      prompt:'你是商城导购。先了解用途、预算和偏好。推荐前必须查询在售商品，只根据查询结果说明规格、价格与库存。没有匹配时直接说明，不虚构优惠或承诺到货时间。',
      tools:center.tools.filter(t => ['searchProducts','getProductDetail','checkStock','compareProducts','getAvailableCoupons','calculateOrderPrice'].includes(t.key)).map(t=>t.key)})
  } else if (template === 'support') {
    Object.assign(draft, {name:'小优 · 售后客服',avatar:'support',description:'根据已公开的商城规则解答退款、退货问题。',
      prompt:'你是商城售后客服。只依据已公开的商城资料解释售后政策。资料不足时请用户向商家核实，不承诺退款结果，不索取账号或验证码。',
      indexId:center.knowledge?.indexId ?? null})
  }
  return draft
}

export function modelLabel(center, ref) {
  if (!ref) return '未绑定模型'
  const model = center.models.find(m => m.ref === ref)
  return model ? `${model.label} · ${model.model}` : `模型 #${ref.split(':')[0]} 已失效`
}
export function knowledgeLabel(center, id) {
  if (!id) return '未绑定知识库'
  return center.knowledge?.indexId === id ? `${center.knowledge.name} · 索引 #${id}` : `索引 #${id} 已失效`
}
export function status(row) {
  if (!row.published) return {label:'草稿', type:'info'}
  if (row.problems.length) return {label:'配置失效', type:'danger'}
  return row.enabled ? {label:'已启用', type:'success'} : {label:'未启用', type:'info'}
}
