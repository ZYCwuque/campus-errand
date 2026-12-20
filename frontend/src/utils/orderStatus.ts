import type { Dispute, ErrandOrder } from '../api/types'

/**
 * 订单状态展示配置。
 *
 * 后端只返回状态码，前端统一在这里映射中文文案、Element Plus 颜色和用户提示。
 * 投诉场景会结合当前用户身份区分“我发起的投诉”和“我被投诉”。
 */
export type StatusTagType = 'primary' | 'success' | 'warning' | 'info' | 'danger'

export interface OrderStatusContext {
  currentUserId?: number
  disputesByOrder?: Record<number, Dispute[]>
}

export function latestDispute(order: ErrandOrder, context?: OrderStatusContext) {
  return context?.disputesByOrder?.[order.id]?.[0]
}

export function isAccused(order: ErrandOrder, context?: OrderStatusContext) {
  const dispute = latestDispute(order, context)
  const currentUserId = context?.currentUserId
  if (!currentUserId || !dispute) return false
  if (currentUserId === dispute.initiatorId) return false
  return currentUserId === order.requesterId || currentUserId === order.runnerId
}

export function isHelpLikeOrder(order?: ErrandOrder | null) {
  return Boolean(order && ['HELP', 'DOCUMENT', 'QUEUE', 'OTHER'].includes(order.type))
}

export function statusText(status: string, order?: ErrandOrder, context?: OrderStatusContext) {
  if (order && ['DISPUTED', 'DISPUTE_RESOLVED'].includes(status)) {
    const dispute = latestDispute(order, context)
    if (dispute && context?.currentUserId === dispute.initiatorId) {
      return status === 'DISPUTED' ? '我的投诉处理中' : '投诉已处理'
    }
    if (isAccused(order, context)) {
      return status === 'DISPUTED' ? '被投诉处理中' : '已被投诉'
    }
  }
  if (isHelpLikeOrder(order)) {
    const helpMap: Record<string, string> = {
      PENDING: '待接单',
      ACCEPTED: '已接单',
      PICKED_UP: '进行中',
      DELIVERED: '服务已完成',
      COMPLETED: '已确认完成',
      CANCELED: '已取消',
      DISPUTED: '投诉中',
      DISPUTE_RESOLVED: '投诉已处理',
    }
    return helpMap[status] || status
  }
  const map: Record<string, string> = {
    PENDING: '待接单',
    ACCEPTED: '已接单',
    PICKED_UP: '已取件',
    DELIVERED: '已送达',
    COMPLETED: '已完成',
    CANCELED: '已取消',
    DISPUTED: '投诉中',
    DISPUTE_RESOLVED: '投诉已处理',
  }
  return map[status] || status
}

export function statusType(status: string, order?: ErrandOrder, context?: OrderStatusContext): StatusTagType {
  if (order && ['DISPUTED', 'DISPUTE_RESOLVED'].includes(status) && isAccused(order, context)) {
    return 'danger'
  }
  const map: Record<string, StatusTagType> = {
    PENDING: 'warning',
    ACCEPTED: 'primary',
    PICKED_UP: 'primary',
    DELIVERED: 'success',
    COMPLETED: 'success',
    CANCELED: 'info',
    DISPUTED: 'danger',
    DISPUTE_RESOLVED: 'success',
  }
  return map[status] || 'info'
}

export function orderHint(order: ErrandOrder, context?: OrderStatusContext) {
  if (order.isTimeout === 1 && order.timeoutReason) return `超时提醒：${order.timeoutReason}`
  if (order.status === 'PENDING') return '等待跑腿员接单，发布者可取消'
  if (isHelpLikeOrder(order)) {
    if (order.status === 'ACCEPTED') return '跑腿员已接单，请保持沟通并按约定开始处理'
    if (order.status === 'PICKED_UP') return '任务正在处理，请保持沟通'
    if (order.status === 'DELIVERED') return '跑腿员已标记服务完成，等待学生确认'
    if (order.status === 'COMPLETED') return '服务已确认完成，可以评价'
  }
  if (order.status === 'ACCEPTED') return '跑腿员已接单，请尽快取件'
  if (order.status === 'PICKED_UP') return '物品已取到，正在送达'
  if (order.status === 'DELIVERED') return '等待学生确认完成'
  if (order.status === 'COMPLETED') return '订单已完成，可以评价'
  if (order.status === 'DISPUTED') return '投诉处理中，请等待管理员处理'
  if (order.status === 'DISPUTE_RESOLVED') {
    const dispute = latestDispute(order, context)
    return dispute?.adminResult ? `处理结果：${dispute.adminResult}` : '投诉已由管理员处理'
  }
  return '订单已结束'
}

export function canDispute(order: ErrandOrder) {
  return Boolean(order.runnerId) && !['PENDING', 'COMPLETED', 'CANCELED', 'DISPUTED', 'DISPUTE_RESOLVED'].includes(order.status)
}
