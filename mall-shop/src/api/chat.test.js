import {test} from 'node:test'
import assert from 'node:assert/strict'
import {chatStream} from './chat.js'

test('UTF-8 text and CRLF can split at any byte, credentials stay out of the URL', async t => {
  const payload = 'event:delta\r\ndata:{"value":"耳机\\n¥499"}\r\n\r\nevent:done\ndata:{"value":"key"}\n\n'
  t.mock.method(globalThis, 'fetch', async (url, options) => {
    assert.equal(url, '/api/ai/chat/stream')
    assert.equal(options.headers.Authorization, 'Bearer test')
    const data = new ReadableStream({start(controller) {
      for (const byte of new TextEncoder().encode(payload)) controller.enqueue(Uint8Array.of(byte))
      controller.close()
    }})
    return new Response(data, {headers:{'Content-Type':'text/event-stream;charset=UTF-8'}})
  })
  let answer = ''
  const key = await chatStream({message:'预算'}, 'test', undefined, text => { answer += text })
  assert.equal(key, 'key')
  assert.equal(answer, '耳机\n¥499')
})

test('quota and concurrency rejection before SSE show the server message without retry', async t => {
  for(const status of [429,503]) {
    const msg=status===429 ? '今天的模型调用额度已用完' : '暂时无法核对 AI 额度'
    const stub=t.mock.method(globalThis,'fetch',async()=>Response.json({msg},{status}))
    await assert.rejects(chatStream({}, 'test'), {message:msg})
    assert.equal(stub.mock.callCount(),1)
    stub.mock.restore()
  }
})

test('configuration and stream errors are visible to the customer', async t => {
  t.mock.method(globalThis, 'fetch', async () => Response.json({code:7001,msg:'客服尚未配置'}))
  await assert.rejects(chatStream({}, 'test'), /客服尚未配置/)
  globalThis.fetch.mock.mockImplementation(async () => new Response('event:failure\ndata:{"value":"稍后再试"}\n\n',
    {headers:{'Content-Type':'text/event-stream'}}))
  await assert.rejects(chatStream({}, 'test'), /稍后再试/)
})

test('server references are separate from text and committed only on done', async t => {
  const refs = [{filename:'政策.md',seq:2,content:'**退货？** 请联系商家。'}]
  const chunk = (name,value) => `event:${name}\ndata:${JSON.stringify({value})}\n\n`
  let payload = chunk('delta','回答') + chunk('sources',refs)
  t.mock.method(globalThis,'fetch',async () => new Response(payload,{headers:{'Content-Type':'text/event-stream'}}))
  let sources, answer = ''
  const run = () => chatStream({},'test',undefined,text => { answer+=text },data => { sources=data })
  await assert.rejects(run(), /回复中断/)
  assert.equal(sources,undefined)
  payload += chunk('done','k')
  assert.equal(await run(),'k')
  assert.deepEqual(sources,refs)
  assert.equal(answer,'回答回答')
})

test('only committed server metadata supplies cards and feedback IDs', async t => {
  const chunk = (name,value) => `event:${name}\ndata:${JSON.stringify({value})}\n\n`
  const products = [{spuId:3, variants:[{skuId:5,stock:1,price:9}]}]
  let payload = chunk('delta','{"orders":[{"number":"123"}]}') + chunk('meta',{messageId:7,products,role:'user',content:'覆盖回答'})
  t.mock.method(globalThis,'fetch',async () => new Response(payload,{headers:{'Content-Type':'text/event-stream'}}))
  let meta
  const run=()=>chatStream({},'test',undefined,()=>{},undefined,m=>{meta=m})
  await assert.rejects(run(),/回复中断/)
  assert.equal(meta,undefined)
  payload+=chunk('done','abc')
  assert.equal(await run(),'abc')
  assert.deepEqual(meta,{messageId:7,products})
})

test('guide progress is live, but only a matching completed release can supply a trace', async t => {
  const chunk = (name,value) => `event:${name}\ndata:${JSON.stringify({value})}\n\n`
  const guide={id:3,version:2}, step={number:1,label:'商品搜索',success:true,elapsedMs:5}
  const trace={...guide,name:'导购',reason:'DONE',rounds:2,elapsedMs:90,steps:[step]}
  const raw={...step,arguments:'hidden'}
  let payload=chunk('step',{...raw,number:2})+chunk('step',raw)+chunk('step',raw)+
    chunk('meta',{messageId:9,agent:{...trace,steps:[raw],prompt:'hidden'}})
  t.mock.method(globalThis,'fetch',async () => new Response(payload,{headers:{'Content-Type':'text/event-stream'}}))
  const progress=[]
  let meta
  const run=selected=>chatStream({guide:selected},'test',undefined,()=>{},undefined,m=>{meta=m},s=>progress.push(s))
  await assert.rejects(run(guide), /回复中断/)
  assert.deepEqual(progress,[step])
  assert.equal(meta,undefined)
  payload+=chunk('done','key')
  await run(guide)
  assert.deepEqual(meta,{messageId:9,agent:trace})
  await run({...guide,version:1})
  assert.deepEqual(meta,{messageId:9})
  progress.length=0
  await run(undefined)
  assert.deepEqual(progress,[])
  assert.deepEqual(meta,{messageId:9})
})

test('only completed guide quotes or matching review events may present a cart plan', async t => {
  const chunk = (name,value) => `event:${name}\ndata:${JSON.stringify({value})}\n\n`
  const guide={id:4,version:2}, agent={...guide,reason:'DONE',name:'导购',rounds:2,steps:[],elapsedMs:25}
  const item={skuId:2,spuId:1,name:'耳机',skuName:'黑',unitPrice:499,quantity:2}
  const plan={id:37,state:'PENDING',items:[item],expiresAt:Date.now()+60000}
  let payload,meta
  t.mock.method(globalThis,'fetch',async () => new Response(payload,{headers:{'Content-Type':'text/event-stream'}}))
  const run=(trace,p,done=true)=>{
    payload=chunk('delta',JSON.stringify({cartPlan:plan}))+chunk('meta',{messageId:37,agent:trace,cartPlan:p})+(done?chunk('done','k'):'')
    return chatStream({guide},'test',undefined,()=>{},undefined,m=>{meta=m})
  }
  await assert.rejects(run(agent,plan,false),/回复中断/)
  assert.equal(meta,undefined)
  await run(agent,{...plan,url:'unsafe',items:[{...item,operation:'untrusted'}]})
  assert.deepEqual(meta.cartPlan,plan)
  for(const p of [undefined,{...plan,id:30},{...plan,state:'AUTO'}, {...plan,items:[item,item]}, {...plan,items:[{...item,quantity:0}]}]) {
    await run(agent,p)
    assert.equal(meta.cartPlan,undefined)
  }
  await run({...agent,reason:'NO_QUOTE'},plan)
  assert.equal(meta.cartPlan,undefined)
  await run({...agent,reason:'CART_REVIEW'},{...plan,id:35})
  assert.equal(meta.cartPlan.id,35)
})
