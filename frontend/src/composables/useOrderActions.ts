import { ElMessage, ElMessageBox } from 'element-plus'
import type { ErrandOrder } from '../api/types'

/**
 * 订单动作确认封装。
 *
 * 取消、确认完成等操作需要二次确认，这里统一封装 Element Plus 确认弹窗，
 * 页面只关心“用户确认后执行哪一个异步动作”。
 */
export function useOrderActions(refresh: () => Promise<void>) {
  async function runAction(action: () => Promise<ErrandOrder>, message: string) {
    try {
      await action()
      ElMessage.success(message)
      await refresh()
    } catch (error) {
      ElMessage.error(error instanceof Error ? error.message : '操作失败')
    }
  }

  async function confirmAction(title: string, message: string, action: () => Promise<ErrandOrder>, success: string) {
    try {
      await ElMessageBox.confirm(message, title, {
        type: 'warning',
        confirmButtonText: '确认',
        cancelButtonText: '取消',
      })
      await runAction(action, success)
    } catch (error) {
      if (error !== 'cancel') {
        ElMessage.info('操作已取消')
      }
    }
  }

  return {
    runAction,
    confirmAction,
  }
}
