import {url} from './agent.js'

// 切换工具时保留选品，但只发送当前工具声明的字段。
export function argumentsFor(schema, values, lines) {
  const args={}
  for(const key of Object.keys(schema.properties)) {
    if(key==='items') args.items=lines.map(({skuId,quantity})=>({skuId,quantity}))
    else if(key==='skuIds') args.skuIds=lines.map(line=>line.skuId)
    else if(values[key]!=null && values[key]!=='') args[key]=values[key]
  }
  return args
}
export function requestFor(call,row,draft) {
  if(row) return [`${url}/${row.id}/debug`,{version:row.published,call}]
  if(draft) return [`${url}/preview`,{config:draft,call}]
  return [`${url}/tools/test`,call]
}
export function validateLines(lines,compare) {
  if(compare && (lines.length<2 || lines.length>4)) return '请选择 2 至 4 个规格'
  if(!lines.length || lines.length>10) return '请选择 1 至 10 个规格'
  if(lines.some(l=>!Number.isSafeInteger(l.skuId) || l.skuId<1)) return '请填写有效的 SKU ID'
  if(new Set(lines.map(l=>l.skuId)).size!==lines.length) return '规格重复，请修改同一行的数量'
  if(!compare && lines.some(l=>!Number.isInteger(l.quantity) || l.quantity<1 || l.quantity>99)) return '每种规格的数量为 1 至 99'
  return ''
}
