/**
 * 订单操作守卫。
 *
 * 页面上的接单、取件、送达、确认完成、取消都共享同一套并发保护：
 * 1. 按订单 ID 同步加锁，连点或同单并发操作只允许第一个请求发出；
 * 2. 请求期间通过 onPendingChange 暴露处理中状态，用于禁用按钮；
 * 3. 后端返回状态冲突时给出友好提示并刷新列表或详情；
 * 4. 成功、失败、超时、取消都会在 finally 中解锁，保证可以继续重试。
 */

export type OrderActionStatus = 'success' | 'conflict' | 'timeout' | 'error' | 'cancelled' | 'skipped'

export interface OrderActionOutcome<T = unknown> {
  status: OrderActionStatus
  orderId: number
  value?: T
  error?: unknown
  message?: string
  retryable?: boolean
}

export interface OrderActionRefreshContext {
  orderId: number
  error: unknown
  message: string
}

export interface OrderActionGuardOptions {
  timeoutMs?: number
  onPendingChange?: (orderId: number, pending: boolean) => void
  refresh?: (context: OrderActionRefreshContext) => void | Promise<void>
  onConflict?: (context: OrderActionRefreshContext) => void
}

export interface OrderActionRunOptions {
  timeoutMs?: number
}

/** 用户主动取消确认或定位失败时抛出，守卫静默解锁且不提示失败。 */
export class OrderActionCancelledError extends Error {
  constructor() {
    super('订单操作已取消')
    this.name = 'OrderActionCancelledError'
  }
}

const ORDER_CONFLICT_PATTERNS = [
  '订单已变更',
  '请刷新后重试',
  '订单不是待接单状态',
  '当前状态不支持取消',
  '当前状态下学生不能直接取消',
  '当前订单状态不允许',
  '当前订单状态不支持',
  '非法订单状态流转',
  '跑腿员仅可取消已接单未取件订单',
  '跑腿员已取件',
  '任务已开始处理',
  '仅接单跑腿员可执行该操作',
  '仅发布者可确认完成',
  '仅订单相关方可取消',
  '订单未接单',
  '订单暂无跑腿员',
  '订单未分配跑腿员',
  '订单完成后才能评价',
  '系统仅可自动取消待接单超时订单',
]

function readErrorRecord(error: unknown): Record<string, unknown> | null {
  if (error && typeof error === 'object') return error as Record<string, unknown>
  return null
}

export function resolveOrderActionErrorMessage(error: unknown, fallback = '操作失败'): string {
  if (typeof error === 'string' && error.trim()) return error.trim()
  const record = readErrorRecord(error)
  if (!record) return fallback
  const response = record.response as { data?: { message?: unknown } } | undefined
  if (typeof response?.data?.message === 'string' && response.data.message.trim()) {
    return response.data.message.trim()
  }
  if (typeof record.message === 'string' && record.message.trim()) return record.message.trim()
  return fallback
}

export function isOrderActionCancelled(error: unknown): boolean {
  if (error instanceof OrderActionCancelledError) return true
  const record = readErrorRecord(error)
  return record?.code === 'ORDER_ACTION_CANCELLED' || record?.name === 'OrderActionCancelledError'
}

export function isOrderActionTimeout(error: unknown): boolean {
  const record = readErrorRecord(error)
  if (!record) return false
  if (record.isOrderActionTimeout === true) return true
  if (record.code === 'ORDER_ACTION_TIMEOUT' || record.code === 'ECONNABORTED' || record.code === 'ETIMEDOUT') return true
  if (record.name === 'TimeoutError') return true
  const message = resolveOrderActionErrorMessage(error, '')
  return /timeout|timed out|请求超时/i.test(message)
}

export function isOrderActionConflict(error: unknown): boolean {
  const record = readErrorRecord(error)
  if (record) {
    if (record.code === 'ORDER_CONFLICT' || record.code === 409 || record.status === 409) return true
    const response = record.response as { status?: unknown; data?: { code?: unknown } } | undefined
    if (response?.status === 409 || response?.data?.code === 409) return true
  }
  const message = resolveOrderActionErrorMessage(error, '')
  return ORDER_CONFLICT_PATTERNS.some((pattern) => message.includes(pattern))
}

export function resolveOrderConflictMessage(error: unknown): string {
  const raw = resolveOrderActionErrorMessage(error, '订单状态已发生变化')
  const cleaned = raw.replace(/[，,。.\s]*请刷新后重试[。.]?$/u, '').trim()
  if (!cleaned || cleaned === '订单已变更') {
    return '订单已被其他操作更新，已刷新最新状态，请确认后重试'
  }
  return `${cleaned}，已刷新最新状态，请确认后重试`
}

function createTimeoutError(): Error & { code: string; isOrderActionTimeout: boolean } {
  const error = new Error('请求超时，请稍后重试') as Error & { code: string; isOrderActionTimeout: boolean }
  error.code = 'ORDER_ACTION_TIMEOUT'
  error.isOrderActionTimeout = true
  return error
}

function withTimeout<T>(promise: Promise<T>, timeoutMs: number): Promise<T> {
  if (!Number.isFinite(timeoutMs) || timeoutMs <= 0) return promise
  return new Promise<T>((resolve, reject) => {
    const timer = setTimeout(() => reject(createTimeoutError()), timeoutMs)
    promise.then(
      (value) => {
        clearTimeout(timer)
        resolve(value)
      },
      (error) => {
        clearTimeout(timer)
        reject(error)
      },
    )
  })
}

export function createOrderActionGuard(options: OrderActionGuardOptions = {}) {
  const defaultTimeoutMs = options.timeoutMs ?? 15000
  const pendingOrderIds = new Set<number>()

  function isPending(orderId: number | string): boolean {
    return pendingOrderIds.has(Number(orderId))
  }

  async function run<T>(
    orderId: number,
    task: () => Promise<T> | T,
    runOptions: OrderActionRunOptions = {},
  ): Promise<OrderActionOutcome<T>> {
    const key = Number(orderId)
    if (!Number.isFinite(key)) {
      return { status: 'error', orderId: key, message: '订单编号无效', retryable: false }
    }
    if (pendingOrderIds.has(key)) {
      return { status: 'skipped', orderId: key, message: '订单操作处理中，请稍候', retryable: false }
    }
    // 同步占位：在第一个 await 之前完成检查与写入，保证连点时只有第一次能进入任务。
    pendingOrderIds.add(key)
    const timeoutMs = runOptions.timeoutMs ?? defaultTimeoutMs
    try {
      options.onPendingChange?.(key, true)
      const value = await withTimeout(Promise.resolve(task()), timeoutMs)
      return { status: 'success', orderId: key, value, retryable: false }
    } catch (error) {
      if (isOrderActionCancelled(error)) {
        return { status: 'cancelled', orderId: key, error, message: '订单操作已取消', retryable: true }
      }
      if (isOrderActionTimeout(error)) {
        return { status: 'timeout', orderId: key, error, message: '请求超时，已恢复操作，请检查订单状态后重试', retryable: true }
      }
      if (isOrderActionConflict(error)) {
        const message = resolveOrderConflictMessage(error)
        if (options.refresh) {
          try {
            await options.refresh({ orderId: key, error, message })
          } catch {
            // 刷新失败不能阻塞解锁，否则该订单会一直停留在处理中。
          }
        }
        options.onConflict?.({ orderId: key, error, message })
        return { status: 'conflict', orderId: key, error, message, retryable: true }
      }
      const message = resolveOrderActionErrorMessage(error, '操作失败')
      return { status: 'error', orderId: key, error, message, retryable: true }
    } finally {
      pendingOrderIds.delete(key)
      options.onPendingChange?.(key, false)
    }
  }

  return {
    run,
    isPending,
  }
}
