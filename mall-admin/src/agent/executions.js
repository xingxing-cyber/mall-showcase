export const results={DONE:'已完成',STOPPED:'提前结束',CART_REVIEW:'清单复核'}
export const reasons={...results,NO_MATCH:'无匹配商品',NO_EVIDENCE:'缺少依据',NO_QUOTE:'未完成试算',
  TOOL_ERROR:'工具校验失败',REVOKED:'配置已变更',TIMEOUT:'执行超时',TOKEN_LIMIT:'Token 达限',
  CONTEXT_LIMIT:'上下文达限',STEP_LIMIT:'步数达限',COST_LIMIT:'费用达限',DENIED:'工具未授权',
  UNVERIFIED:'数据未核实',REPEATED:'重复调用',INVALID_RESPONSE:'响应异常',MODEL_ERROR:'模型不可用',CANCELLED:'已取消'}
export const plans={PENDING:'待确认',ADDED:'已加购',DECLINED:'买家拒绝',EXPIRED:'已过期',CHANGED:'商品或价格变动',
  STOCK_CHANGED:'库存变动或不足',REPLACED:'已被新清单替代',REVOKED:'导购已撤下'}
export const outcomes={SUCCESS:'成功',FAILED:'失败',CANCELLED:'取消',TIMEOUT:'超时'}
export const duration=ms=>ms<1000?`${ms} ms`:`${(ms/1000).toFixed(2)} 秒`
export const number=value=>value==null?'—':value.toLocaleString('zh-CN')
export const money=value=>value==null?'—':value>0 && value<0.000001?'< ¥0.000001':
  '¥'+value.toLocaleString('zh-CN',{minimumFractionDigits:2,maximumFractionDigits:6})
export const stamp=value=>value?.replace('T',' ').slice(0,19) || '—'
export const share=(ms,total)=>total>0?`${Math.min(100,Math.max(0,100*ms/total))}%`:'0%'
export const validId=value=>/^[1-9]\d{0,18}$/.test(value) && BigInt(value)<=9223372036854775807n
export const tone=reason=>reason==='DONE'?'good':reason==='CART_REVIEW'?'moving':'pending'
