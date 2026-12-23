import test from 'node:test'
import assert from 'node:assert/strict'
import { allowed } from './roles.js'

test('DEMO can browse business pages but not staff, settings or profiles', () => {
  for (const path of ['/', '/analytics', '/products', '/categories', '/orders', '/shipments', '/refunds',
    '/coupons', '/banners', '/announcements', '/users', '/benefits', '/ai', '/logs']) {
    assert.equal(allowed('DEMO', path), true, path)
  }
  for (const path of ['/profile', '/staff', '/settings', '/new-page']) {
    assert.equal(allowed('DEMO', path), false, path)
    assert.equal(allowed('ADMIN', path), true, path)
  }
  assert.equal(allowed('GUEST', '/'), false)
  assert.equal(allowed('SUPPORT', '/profile'), true)
  assert.equal(allowed('OPS', '/ai'), false)
})
