export function hitRate(hits, misses) {
  const count = hits + misses
  return count ? `${(100 * hits / count).toFixed(1)}%` : '—'
}

export function cacheSummary({ hits, misses, shared }) {
  const total = hits + shared.hits + shared.loads
  return {
    local: hitRate(hits, misses),
    // L2 不能用所有 HTTP 请求作分母；绕过 Redis 直接回源也计入未命中。
    shared: hitRate(shared.hits, shared.loads),
    portions: [hits, shared.hits, shared.loads].map(value => total ? 100 * value / total : 0)
  }
}
