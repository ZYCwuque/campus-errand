/**
 * 页面展示格式化工具。
 *
 * 金额、时间、流水类型等文案统一放在这里，避免不同页面展示不一致。
 */
export function formatMoney(value: unknown) {
  return `¥${Number(value || 0).toFixed(2)}`
}

export function formatDate(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 19) : '-'
}

export function txText(type: string) {
  const map: Record<string, string> = {
    RECHARGE: '充值',
    FREEZE: '冻结',
    ADD_ON_FREEZE: '加带冻结',
    REFUND: '退款',
    SETTLEMENT: '结算',
    WITHDRAW: '提现',
    PAY: '支付',
  }
  return map[type] || type
}

export function userSummary(user: { nickname: string; username: string; phone?: string } | null) {
  if (!user) return '暂无'
  return `${user.nickname}（${user.username}，${user.phone || '无手机号'}）`
}
