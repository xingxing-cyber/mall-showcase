import test from 'node:test'
import assert from 'node:assert/strict'
import { cacheSummary } from './cacheSummary.js'

test('冷启动无样本与零命中区分显示', () => {
  assert.deepEqual(cacheSummary({hits:0,misses:0,shared:{hits:0,loads:0}}),
    {local:'—',shared:'—',portions:[0,0,0]})
  assert.equal(cacheSummary({hits:0,misses:1,shared:{hits:0,loads:1}}).local,'0.0%')
})
test('二级缓存命中率只看进入二级的资料请求，实时查询不计入', () => {
  const data=cacheSummary({hits:80,misses:20,liveReads:104,negativeHits:8,shared:{hits:15,loads:5}})
  assert.deepEqual(data,{local:'80.0%',shared:'75.0%',portions:[80,15,5]})
})
