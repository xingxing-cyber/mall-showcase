// 有意只解析排版，不解析链接、图片、HTML 或可执行动作。流式内容未闭合时保留原文。
const cells = line => line.replace(/^\||\|$/g, '').split('|').map(s => s.trim())
const bullet = /^(?:[-*+]\s+|•\s*|\d+[.)、]\s+)(.+)$/

export function blocks(text) {
  const lines = text.split(/\r?\n/).map(s => s.trim())
  const result = []
  for (let i = 0; i < lines.length; i++) {
    const line = lines[i]
    if (!line) continue
    if (line.includes('|') && lines[i+1]?.includes('|')) {
      const headers = cells(line), rule = cells(lines[i+1])
      if (headers.length >= 2 && headers.length <= 12 && headers.length === rule.length && rule.every(s => /^:?-{3,}:?$/.test(s))) {
        const rows = []
        i++
        while (lines[i+1]?.includes('|')) {
          const row = cells(lines[i+1])
          if (row.length !== headers.length) break
          rows.push(row)
          i++
        }
        result.push({ type:'table', headers, rows })
        continue
      }
    }
    const heading = line.match(/^#{1,6}\s+(.+)$/)
    if (heading || /^【[^】]+】$/.test(line)) {
      result.push({ type:'heading', text:heading?.[1] || line })
    } else if (bullet.test(line) && !line.startsWith('**')) {
      const ordered = /^\d/.test(line), items = []
      while (i < lines.length && !lines[i].startsWith('**') && /^\d/.test(lines[i]) === ordered && bullet.test(lines[i])) {
        items.push(lines[i++].replace(bullet,'$1'))
      }
      i--
      result.push({ type:ordered ? 'ol' : 'ul', items })
    } else {
      result.push({ type:'p', text:line })
    }
  }
  return result
}

// 推荐问题来自固定文案，只在买家点击时才会发起新请求。
export function suggestions(messages) {
  const reply = messages.at(-1)
  if (!reply || reply.role !== 'assistant' || reply.failed) return []
  const questions = messages.filter(m => m.role==='user').slice(-6).map(m => m.content)
  const last = questions.at(-1) || ''
  let options = []
  if (reply.products?.length) options = ['这些商品有哪些规格？','哪款价格最低？']
  else if (reply.orders?.length) options = ['怎么查看物流信息？','怎么申请退款？','如何查看退款进度？']
  else if (/优惠券|领券|用券/.test(last)) options = ['优惠券过期了还能用吗？','退款后优惠券还会回来吗？','积分和优惠券能一起用吗？']
  else if (/退|售后|寄回|不喜欢|运费谁出/.test(last)) options = ['退货运费谁出？','确认收货后还能退款吗？','退款后优惠券还会回来吗？','如何查看退款进度？']
  else if (/快递|发货|物流/.test(last)) options = ['怎么查看物流信息？','快递显示签收但没收到怎么办？']
  return options.filter(s => !questions.includes(s)).slice(0,2)
}
