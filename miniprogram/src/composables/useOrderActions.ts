import type { ErrandOrder } from '../api/types'

/**
 * 订单动作确认封装。
 *
 * 小程序版使用 uni.showToast / uni.showModal 替代 Element Plus 的 ElMessage / ElMessageBox。
 */
export function useOrderActions(refresh: () => Promise<void>) {
  async function runAction(action: () => Promise<ErrandOrder>, message: string) {
    try {
      await action()
      uni.showToast({ title: message, icon: 'success' })
      await refresh()
    } catch (error) {
      uni.showToast({
        title: error instanceof Error ? error.message : '操作失败',
        icon: 'error',
      })
    }
  }

  function confirmAction(
    title: string,
    content: string,
    action: () => Promise<ErrandOrder>,
    success: string,
  ) {
    uni.showModal({
      title,
      content,
      confirmText: '确认',
      cancelText: '取消',
      success: (res) => {
        if (res.confirm) {
          runAction(action, success)
        }
      },
    })
  }

  return { runAction, confirmAction }
}
