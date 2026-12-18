import {test} from 'node:test'
import assert from 'node:assert/strict'
import {acceptPlan} from './cartPlan.js'

test('a follow-up moves one decision; a new quote replaces pending plans only',()=>{
  const original={cartPlan:{id:2,state:'PENDING'}}
  const reviewed={cartPlan:{id:2,state:'PENDING'},agent:{reason:'CART_REVIEW'}}
  const added={cartPlan:{id:1,state:'ADDED'}}
  const messages=[added,original,reviewed]
  acceptPlan(messages,reviewed)
  assert.equal(original.planMoved,true)
  assert.equal(original.cartPlan,undefined)
  assert.equal(reviewed.cartPlan.state,'PENDING')
  const fresh={cartPlan:{id:3,state:'PENDING'},agent:{reason:'DONE'}}
  messages.push(fresh)
  acceptPlan(messages,fresh)
  assert.equal(added.cartPlan.state,'ADDED')
  assert.equal(reviewed.cartPlan.state,'REPLACED')
  assert.equal(fresh.cartPlan.state,'PENDING')
})
