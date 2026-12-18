import test from 'node:test'
import assert from 'node:assert/strict'
import {newDraft, modelLabel, knowledgeLabel, status} from './agent.js'

const center = {models:[{ref:'1:ref',label:'主模型',model:'chat'}],knowledge:{indexId:2,name:'问答'},tools:[{key:'searchProducts'}]}
test('templates use available bindings only and never share tool permissions', () => {
  const a = newDraft(center,'shop')
  assert.deepEqual(a.tools,['searchProducts'])
  a.tools.length=0
  assert.deepEqual(newDraft(center,'shop').tools,['searchProducts'])
  assert.equal(newDraft(center,'support').indexId,2)
  assert.deepEqual(newDraft(center,'support').tools,[])
  const empty = {models:[],tools:[]}
  assert.equal(newDraft(empty,'support').indexId,null)
  assert.equal(newDraft(empty).modelRef,null)
  assert.deepEqual(newDraft(empty,'shop').tools,[])
})
test('stale references never switch to a replacement silently', () => {
  assert.match(modelLabel(center,'1:old'),/已失效/)
  assert.equal(modelLabel(center,'1:ref'),'主模型 · chat')
  assert.match(knowledgeLabel(center,1),/已失效/)
  assert.equal(status({published:1,enabled:true,problems:['失效']}).type,'danger')
  assert.equal(status({published:0}).label,'草稿')
})
