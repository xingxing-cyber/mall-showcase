import test from 'node:test'
import assert from 'node:assert/strict'
import { countdown, saleStatus } from './flash.js'

const sale = { startsAt: 100, endsAt: 200, remaining: 1, available: 1 }
test('抢购窗口含开始、不含结束，库存与名额分别判断', () => {
  assert.equal(saleStatus(sale,99),'即将开始')
  assert.equal(saleStatus(sale,100),'抢购中')
  assert.equal(saleStatus(sale,200),'已结束')
  assert.equal(saleStatus({...sale,remaining:0},110),'已抢完')
  assert.equal(saleStatus({...sale,available:0},110),'暂不可售')
  assert.equal(saleStatus({...sale,state:'FAILED'},110),'抢购中')
})
test('停止活动后仍能追踪排队和成单结果，关单后不能再抢', () => {
  const closed = {...sale, stopped:1, remaining:0}
  assert.equal(saleStatus({...closed,state:'QUEUED'},300),'正在排队')
  assert.equal(saleStatus({...closed,orderNo:'123'},300),'已成单')
  assert.equal(saleStatus({...sale,state:'RELEASED',orderNo:'123'},130),'订单已关闭')
  assert.equal(countdown(86400001),'1 天 00:00:01')
  assert.equal(countdown(-1),'00:00:00')
})
