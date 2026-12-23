import test from 'node:test'
import assert from 'node:assert/strict'
import {percent,passed,counts,delta,verdict} from './quality.js'

test('quality distinguishes no evidence, zero completion and percentage points',()=>{
  assert.equal(percent(0,0),'—')
  assert.equal(percent(0,2),'0.0%')
  assert.equal(percent(1,3),'33.3%')
  const a={tasks:3,completed:2},b={tasks:2,completed:1}
  assert.equal(delta(a,b),'比对照高 16.7 个百分点')
  assert.equal(delta(b,a),'比对照低 16.7 个百分点')
  assert.equal(delta(a,{tasks:0}),'')
  assert.equal(delta(a,null),'')
})
test('quality orders reasons by count and separates a correct over-budget answer from failure',()=>{
  assert.deepEqual(counts({STEP_LIMIT:1,DONE:4}),[['DONE',4],['STEP_LIMIT',1]])
  assert.equal(passed([{result:'PASS',within:false},{result:'STEP_LIMIT'}]),1)
  assert.equal(verdict(6504,false),'¥6504 · 超预算')
})
