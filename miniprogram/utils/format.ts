/**
 * 页面展示格式化工具。
 */
export function formatMoney(value: unknown) {
  return `¥${Number(value || 0).toFixed(2)}`
}

export function formatDate(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 19) : '-'
}

export function formatDistance(value?: number | string | null) {
  const meters = Number(value || 0)
  if (!Number.isFinite(meters) || meters <= 0) return '0米'
  if (meters < 1000) return `${Math.round(meters)}米`
  return `${(meters / 1000).toFixed(meters >= 10000 ? 1 : 2)}公里`
}

export function txText(type?: string) {
  const key = String(type || '').trim().toUpperCase()
  const map: Record<string, string> = {
    RECHARGE: '充值',
    FREEZE: '下单支付',
    ADD_ON_FREEZE: '追加支付',
    REFUND: '订单退款',
    SETTLEMENT: '跑腿收入',
    WITHDRAW: '提现',
    PAY: '支付',
    ORDER_FREEZE: '下单支付',
    ORDER_REFUND: '订单退款',
    ORDER_SETTLEMENT: '跑腿收入',
    WITHDRAWAL: '提现',
  }
  return key ? (map[key] || '交易') : '交易'
}

export function displayName(user?: { nickname?: string; username?: string } | null) {
  if (!user) return '未知用户'
  return displayUserName(user.nickname || user.username)
}

export function displayUserName(name?: string | number | null) {
  const raw = String(name ?? '').trim()
  const map: Record<string, string> = {
    student: '学生演示账号',
    runner: '跑腿员演示账号',
    admin: '管理员演示账号',
    'Student Demo': '学生演示账号',
    'Runner Demo': '跑腿员演示账号',
    'Admin Demo': '管理员演示账号',
  }
  return map[raw] || raw || '未知用户'
}

export function userSummary(user: { nickname?: string; username?: string; phone?: string } | null) {
  if (!user) return '暂无'
  return `${displayName(user)}，${user.phone || '无手机号'}`
}
