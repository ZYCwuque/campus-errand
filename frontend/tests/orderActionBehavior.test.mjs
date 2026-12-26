import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import {
  OrderActionCancelledError,
  createOrderActionGuard,
  isOrderActionConflict,
  resolveOrderConflictMessage,
} from '../src/utils/orderActionGuard.ts'

function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  return { promise, resolve, reject }
}

test('同一订单五次连点只发送一次请求', async () => {
  const gate = deferred()
  const pendingEvents = []
  let calls = 0
  const guard = createOrderActionGuard({
    onPendingChange(orderId, pending) {
      pendingEvents.push([orderId, pending])
    },
  })
  const task = () => {
    calls += 1
    return gate.promise
  }

  const outcomes = [
    guard.run(1001, task),
    guard.run(1001, task),
    guard.run(1001, task),
    guard.run(1001, task),
    guard.run(1001, task),
  ]

  assert.equal(calls, 1)
  assert.equal(guard.isPending(1001), true)
  assert.deepEqual(pendingEvents, [[1001, true]])

  gate.resolve({ id: 1001, status: 'ACCEPTED' })
  const results = await Promise.all(outcomes)

  assert.equal(results[0].status, 'success')
  assert.equal(results[0].value.status, 'ACCEPTED')
  for (const result of results.slice(1)) {
    assert.equal(result.status, 'skipped')
  }
  assert.equal(calls, 1)
  assert.equal(guard.isPending(1001), false)
  assert.deepEqual(pendingEvents, [[1001, true], [1001, false]])
})

test('同一订单的确认完成与取消操作互斥', async () => {
  const confirmGate = deferred()
  let confirmCalls = 0
  let cancelCalls = 0
  const guard = createOrderActionGuard()

  const confirmPromise = guard.run(2002, () => {
    confirmCalls += 1
    return confirmGate.promise
  })
  const cancelPromise = guard.run(2002, () => {
    cancelCalls += 1
    return Promise.resolve({ id: 2002, status: 'CANCELED' })
  })

  assert.equal(confirmCalls, 1)
  assert.equal(cancelCalls, 0)
  const blockedCancel = await cancelPromise
  assert.equal(blockedCancel.status, 'skipped')

  confirmGate.resolve({ id: 2002, status: 'COMPLETED' })
  const confirmOutcome = await confirmPromise
  assert.equal(confirmOutcome.status, 'success')

  const retryCancel = await guard.run(2002, () => {
    cancelCalls += 1
    return Promise.resolve({ id: 2002, status: 'CANCELED' })
  })
  assert.equal(retryCancel.status, 'success')
  assert.equal(cancelCalls, 1)
})

test('不同订单的操作可以并行执行', async () => {
  const gateA = deferred()
  const gateB = deferred()
  const pending = new Map()
  let callsA = 0
  let callsB = 0
  const guard = createOrderActionGuard({
    onPendingChange(orderId, isPending) {
      pending.set(orderId, isPending)
    },
  })

  const first = guard.run(3001, () => {
    callsA += 1
    return gateA.promise
  })
  const second = guard.run(3002, () => {
    callsB += 1
    return gateB.promise
  })

  assert.equal(callsA, 1)
  assert.equal(callsB, 1)
  assert.equal(guard.isPending(3001), true)
  assert.equal(guard.isPending(3002), true)
  assert.equal(pending.get(3001), true)
  assert.equal(pending.get(3002), true)

  gateB.resolve({ id: 3002 })
  const resultB = await second
  assert.equal(resultB.status, 'success')
  assert.equal(guard.isPending(3002), false)
  assert.equal(pending.get(3002), false)
  assert.equal(guard.isPending(3001), true)

  gateA.resolve({ id: 3001 })
  const resultA = await first
  assert.equal(resultA.status, 'success')
  assert.equal(guard.isPending(3001), false)
  assert.equal(pending.get(3001), false)
})

test('冲突时返回友好提示并刷新，解锁后可重试成功', async () => {
  let refreshCalls = 0
  let refreshOrderId = null
  const guard = createOrderActionGuard({
    async refresh(context) {
      refreshCalls += 1
      refreshOrderId = context.orderId
    },
  })

  const conflictOutcome = await guard.run(4004, async () => {
    throw new Error('订单已变更，请刷新后重试')
  })

  assert.equal(conflictOutcome.status, 'conflict')
  assert.equal(conflictOutcome.retryable, true)
  assert.match(conflictOutcome.message, /刷新/)
  assert.match(conflictOutcome.message, /重试/)
  assert.equal(refreshCalls, 1)
  assert.equal(refreshOrderId, 4004)
  assert.equal(guard.isPending(4004), false)

  const retryOutcome = await guard.run(4004, async () => ({ id: 4004, status: 'PICKED_UP' }))
  assert.equal(retryOutcome.status, 'success')
  assert.equal(retryOutcome.value.status, 'PICKED_UP')
  assert.equal(refreshCalls, 1)
})

test('请求超时后释放订单锁并允许再次操作', async () => {
  let calls = 0
  const guard = createOrderActionGuard()

  const timeoutOutcome = await guard.run(5005, () => {
    calls += 1
    throw Object.assign(new Error('请求超时'), { code: 'ECONNABORTED' })
  })

  assert.equal(timeoutOutcome.status, 'timeout')
  assert.equal(timeoutOutcome.retryable, true)
  assert.match(timeoutOutcome.message, /超时/)
  assert.equal(guard.isPending(5005), false)

  const retryOutcome = await guard.run(5005, async () => {
    calls += 1
    return { id: 5005, status: 'DELIVERED' }
  })
  assert.equal(retryOutcome.status, 'success')
  assert.equal(calls, 2)
  assert.equal(guard.isPending(5005), false)
})

test('确认框停留超过原先的 15 秒仍只允许提交一次', async (t) => {
  t.mock.timers.enable({ apis: ['setTimeout'] })
  const dialog = deferred()
  const guard = createOrderActionGuard()
  let calls = 0
  const first = guard.run(50, async () => {
    await dialog.promise
    calls++
  })
  t.mock.timers.tick(20000)
  await Promise.resolve()
  assert.equal((await guard.run(50, () => calls++)).status, 'skipped')
  dialog.resolve()
  assert.equal((await first).status, 'success')
  assert.equal(calls, 1)
  assert.equal(guard.isPending(50), false)
})

test('普通业务异常也会解锁并允许重试', async () => {
  let refreshCalls = 0
  const guard = createOrderActionGuard({
    async refresh() {
      refreshCalls += 1
    },
  })

  const errorOutcome = await guard.run(6006, async () => {
    throw new Error('钱包余额不足，请先充值')
  })

  assert.equal(errorOutcome.status, 'error')
  assert.equal(errorOutcome.message, '钱包余额不足，请先充值')
  assert.equal(refreshCalls, 0)
  assert.equal(guard.isPending(6006), false)

  const retryOutcome = await guard.run(6006, async () => ({ id: 6006 }))
  assert.equal(retryOutcome.status, 'success')
})

test('冲突后刷新失败仍会解锁并可重试', async () => {
  const guard = createOrderActionGuard({
    async refresh() {
      throw new Error('网络异常')
    },
  })

  const conflictOutcome = await guard.run(7007, async () => {
    throw new Error('订单不是待接单状态，无法接单')
  })

  assert.equal(conflictOutcome.status, 'conflict')
  assert.match(conflictOutcome.message, /刷新/)
  assert.match(conflictOutcome.message, /重试/)
  assert.match(conflictOutcome.message, /自动刷新失败/)
  assert.equal(guard.isPending(7007), false)

  const retryOutcome = await guard.run(7007, async () => ({ id: 7007 }))
  assert.equal(retryOutcome.status, 'success')
})

test('取消确认会静默释放订单锁且不触发刷新', async () => {
  let refreshCalls = 0
  const guard = createOrderActionGuard({
    async refresh() {
      refreshCalls += 1
    },
  })

  const outcome = await guard.run(8008, async () => {
    throw new OrderActionCancelledError()
  })

  assert.equal(outcome.status, 'cancelled')
  assert.equal(refreshCalls, 0)
  assert.equal(guard.isPending(8008), false)

  const retryOutcome = await guard.run(8008, async () => ({ id: 8008 }))
  assert.equal(retryOutcome.status, 'success')
})

test('后端状态冲突文案可被识别并转换为友好提示', () => {
  assert.equal(isOrderActionConflict(new Error('订单已变更，请刷新后重试')), true)
  assert.equal(isOrderActionConflict(new Error('订单不是待接单状态，无法接单')), true)
  assert.equal(isOrderActionConflict(new Error('当前状态不支持取消')), true)
  assert.equal(isOrderActionConflict(new Error('钱包余额不足，请先充值')), false)
  assert.match(resolveOrderConflictMessage(new Error('订单已变更，请刷新后重试')), /刷新最新状态/)
  assert.match(resolveOrderConflictMessage(new Error('订单已变更，请刷新后重试')), /重试/)
})

test('订单入口已接入守卫并在请求中禁用按钮', () => {
  const appSource = readFileSync(new URL('../src/App.vue', import.meta.url), 'utf8')
  const orderCardSource = readFileSync(new URL('../src/components/order/OrderCard.vue', import.meta.url), 'utf8')
  const orderDetailSource = readFileSync(new URL('../src/components/order/OrderDetailDrawer.vue', import.meta.url), 'utf8')

  assert.match(appSource, /useOrderActions\(refreshAfterOrderAction\)/)
  assert.match(appSource, /runAction\(order\.id, async \(\) => \{[\s\S]*getRunnerCurrentPosition\(true\)[\s\S]*acceptOrder\(order\.id, currentUser\.value!\.id, runnerLocation\)/)
  assert.match(appSource, /runAction\(order\.id, async \(\) => \{[\s\S]*cancelOrder\(order\.id, operatorId, reason\)/)
  assert.match(appSource, /pickupOrder\(order\.id, operatorId,/)
  assert.match(appSource, /deliverOrder\(order\.id, operatorId,/)
  assert.match(appSource, /confirmAction\(order\.id, '确认完成'/)
  assert.match(orderCardSource, /:disabled="!poolCanAccept \|\| orderPending"/)
  assert.match(orderCardSource, /:disabled="orderPending"/)
  assert.match(orderDetailSource, /:disabled="orderPending"/)
})
