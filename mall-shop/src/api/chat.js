// POST + Authorization 避免把会话凭证或问题放进 URL。每个事件的 data 是一行 JSON。
export async function chatStream(question, token, signal, onText, onSources, onMeta) {
  const res = await fetch('/api/ai/chat/stream', {
    method: 'POST', signal,
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
    body: JSON.stringify(question)
  })
  if (!res.ok || !res.headers.get('content-type')?.includes('text/event-stream')) {
    const body = await res.json().catch(() => ({}))
    throw new Error(body.msg || '客服连接失败，请重新登录后再试')
  }
  const reader = res.body.pipeThrough(new TextDecoderStream()).getReader()
  let pending = '', sources = [], meta
  try {
    while (true) {
      const { value, done } = await reader.read()
      if (done) throw new Error('回复中断，请重试')
      const chunks = (pending + value).split(/\r?\n\r?\n/)
      pending = chunks.pop()
      for (const chunk of chunks) {
        const event = chunk.match(/^event:\s*(\w+)/m)?.[1]
        const data = chunk.match(/^data: *(.*)$/m)?.[1]
        if (!data) continue
        const text = JSON.parse(data).value
        if (event === 'delta') onText(text)
        if (event === 'failure') throw new Error(text)
        if (event === 'sources' && Array.isArray(text)) sources = text
        if (event === 'meta' && Number.isSafeInteger(text?.messageId)) {
          // 只接收服务端专用事件；正文、引用和未知字段不能覆盖角色或生成操作。
          meta = { messageId: text.messageId }
          if (Array.isArray(text.products)) meta.products = text.products
          if (Array.isArray(text.orders)) meta.orders = text.orders
        }
        if (event === 'done') {
          if (meta) onMeta?.(meta)
          if (sources.length) onSources?.(sources)
          return text
        }
      }
    }
  } finally { await reader.cancel() }
}
