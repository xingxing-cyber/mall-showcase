import test from 'node:test'
import assert from 'node:assert/strict'
import {duration,number,money,share,stamp,validId} from './executions.js'

test('missing usage stays unknown, local reviews and small fees remain visible',()=>{
  assert.equal(money(null),'—')
  assert.equal(number(undefined),'—')
  assert.equal(number(0),'0')
  assert.equal(money(0),'¥0.00')
  assert.equal(money(0.0000002),'< ¥0.000001')
  assert.equal(money(1.5002),'¥1.5002')
})
test('execution duration bars are bounded even for sub-millisecond tasks',()=>{
  assert.equal(share(0,0),'0%')
  assert.equal(share(5,4),'100%')
  assert.equal(share(1,4),'25%')
  assert.equal(duration(0),'0 ms')
  assert.equal(duration(1510),'1.51 秒')
  assert.equal(stamp('2026-04-02T03:02:01.123'),'2026-04-02 03:02:01')
})
test('exact task filter accepts positive long IDs without rounding',()=>{
  for(const id of ['1','9223372036854775807']) assert.ok(validId(id))
  for(const id of ['0','-1','1.2','1e2','9223372036854775808','']) assert.ok(!validId(id))
})
