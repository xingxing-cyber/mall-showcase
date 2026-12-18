import test from 'node:test'
import assert from 'node:assert/strict'
import {argumentsFor,requestFor,validateLines} from './tools.js'
import {newDraft} from './agent.js'

const lines=[{skuId:5,quantity:1,name:'电脑'},{skuId:3,quantity:1,name:'耳机'}]
const values={couponId:12,points:0,userId:1,budget:6500,keyword:'电脑',maxPrice:null}
const schema=(...keys)=>({properties:Object.fromEntries(keys.map(k=>[k,{}]))})
test('only declared arguments go to each tool; no UI labels, identities or stale fields',()=>{
  assert.deepEqual(argumentsFor(schema('keyword','maxPrice'),values,lines),{keyword:'电脑'})
  assert.deepEqual(argumentsFor(schema('skuIds'),values,lines),{skuIds:[5,3]})
  assert.deepEqual(argumentsFor(schema('items','points','budget'),values,lines),{
    items:[{skuId:5,quantity:1},{skuId:3,quantity:1}],points:0,budget:6500})
})
test('standalone, draft and published requests have distinct scopes',()=>{
  const call={tool:'searchProducts',arguments:{keyword:'耳机'}}
  const draft={tools:['searchProducts']}
  assert.deepEqual(requestFor(call),['/admin/agents/tools/test',call])
  assert.deepEqual(requestFor(call,null,draft),['/admin/agents/preview',{config:draft,call}])
  assert.deepEqual(requestFor(call,{id:8,published:3},draft),['/admin/agents/8/debug',{version:3,call}])
})
test('selection catches duplicates, quantity bounds and comparison cardinality',()=>{
  assert.equal(validateLines(lines,true),'')
  assert.ok(validateLines([lines[0]],true))
  assert.ok(validateLines([...lines,lines[0]],false))
  assert.ok(validateLines([{skuId:1,quantity:100}],false))
  assert.ok(validateLines([{skuId:1,quantity:0}],false))
  assert.ok(validateLines([{quantity:1}],false))
})
test('shop template grants known tools only, not future registered operations',()=>{
  const center={models:[],tools:['searchProducts','calculateOrderPrice','newTool'].map(key=>({key}))}
  assert.deepEqual(newDraft(center,'shop').tools,['searchProducts','calculateOrderPrice'])
})
