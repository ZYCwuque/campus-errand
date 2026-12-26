import { reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  OrderActionCancelledError,
  createOrderActionGuard,
  type OrderActionOutcome,
} from '../utils/orderActionGuard'

/**
 * 订单动作确认封装。
 *
 * 接单、取件、送达、确认完成、取消等操作统一经过订单守卫：
 * - 同一订单请求期间按钮禁用，重复点击直接忽略；
 * - 成功与冲突都会刷新列表或详情；
 * - 冲突给出友好提示，解锁后可重试。
 */
export function useOrderActions(refresh: () => Promise<void>, options: { timeoutMs?: number } = {}) {
  const pendingOrderIds = reactive<Record<number, boolean>>({})

  const guard = createOrderActionGuard({
    timeoutMs: options.timeoutMs,
    onPendingChange(orderId, pending) {
      if (pending) pendingOrderIds[orderId] = true
      else delete pendingOrderIds[orderId]
    },
    refresh: async () => {
      await refresh()
    },
  })

  async function runAction<T>(
    orderId: number,
    action: () => Promise<T>,
    successMessage: string,
  ): Promise<OrderActionOutcome<T>> {
    const outcome = await guard.run(orderId, action)
    if (outcome.status === 'success') {
      ElMessage.success(successMessage)
      try {
        await refresh()
      } catch (error) {
        ElMessage.error(error instanceof Error ? error.message : '刷新订单失败')
      }
    } else if (outcome.status === 'conflict') {
      ElMessage.warning(outcome.message || '订单状态已变化，已刷新最新状态，请确认后重试')
    } else if (outcome.status === 'timeout' || outcome.status === 'error') {
      ElMessage.error(outcome.message || '操作失败')
    }
    return outcome
  }

  async function confirmAction<T>(
    orderId: number,
    title: string,
    message: string,
    action: () => Promise<T>,
    successMessage: string,
  ): Promise<OrderActionOutcome<T>> {
    return runAction(orderId, async () => {
      try {
        await ElMessageBox.confirm(message, title, {
          type: 'warning',
          confirmButtonText: '确认',
          cancelButtonText: '取消',
        })
      } catch (error) {
        if (error === 'cancel') throw new OrderActionCancelledError()
        if (error === 'close') {
          ElMessage.info('操作已取消')
          throw new OrderActionCancelledError()
        }
        throw error
      }
      return action()
    }, successMessage)
  }

  return {
    pendingOrderIds,
    runAction,
    confirmAction,
  }
}
