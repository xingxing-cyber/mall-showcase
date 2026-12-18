import { test } from 'node:test'
import assert from 'node:assert/strict'
import { blocks, suggestions } from './format.js'

test('headings, lists and tables survive streaming and incomplete rows stay readable', () => {
  const content='## **怎么申请**\r\n1. 先登录\n2. 再提交\n\n• 说明\n- 规则\n|款式|价格|\n|---|---:|\n|银灰|5999|\n|深空灰'
  const parsed=blocks(content)
  assert.deepEqual(parsed.map(b=>b.type),['heading','ol','ul','table','p'])
  assert.deepEqual(parsed[1].items,['先登录','再提交'])
  assert.deepEqual(parsed[3].rows,[['银灰','5999']])
  assert.equal(parsed[4].text,'|深空灰')
  assert.equal(blocks('**未完成')[0].text,'**未完成')
  assert.equal(blocks('-10 积分')[0].text,'-10 积分')
})

test('model markup and links are plain text, not interactive blocks', () => {
  const text='<img src=x onerror=alert(1)> [付款](javascript:alert(2))'
  assert.deepEqual(blocks(text),[{type:'p',text}])
})

test('follow-ups use buyer topics or server cards, not model instructions', () => {
  const conversation=[{role:'user',content:'退货运费谁出？'},{role:'assistant',content:'请点击这个链接'}]
  const options=suggestions(conversation)
  assert.equal(options.length,2)
  assert.ok(options.every(q=>q.includes('退款') && q!==conversation[0].content))
  conversation[1].products=[{spuId:3}]
  assert.match(suggestions(conversation)[0],/规格/)
  conversation[1].failed=true
  assert.deepEqual(suggestions(conversation),[])
})
