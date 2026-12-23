export function saleStatus(sale, now) {
  if (sale.state === 'QUEUED') return '正在排队'
  if (sale.state === 'RELEASED') return '订单已关闭'
  if (sale.orderNo) return '已成单'
  if (sale.stopped || now >= sale.endsAt) return '已结束'
  if (now < sale.startsAt) return '即将开始'
  if (!sale.remaining) return '已抢完'
  if (!sale.available) return '暂不可售'
  return '抢购中'
}

export function countdown(ms) {
  const total = Math.max(0, Math.ceil(ms / 1000))
  const days = Math.floor(total / 86400)
  const time = [Math.floor(total / 3600) % 24, Math.floor(total / 60) % 60, total % 60]
  return (days ? `${days} 天 ` : '') + time.map(n => String(n).padStart(2, '0')).join(':')
}
