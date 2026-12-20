export interface RouteEstimateInput {
  taskType?: string
  tags?: string
  isUrgent?: number
  routeDistanceMeters?: number
  routeDurationMinutes?: number
  backendSuggestedReward?: number
  backendBaseReward?: number
}

export interface RouteRewardEstimate {
  suggestedReward: number
  estimatedMinutes: number
  distanceFee: number
  durationFee: number
  tagFee: number
  detailItems: string[]
}

const handlingMinutesByType: Record<string, number> = {
  EXPRESS: 8,
  FETCH: 8,
  SEND: 8,
  FOOD: 10,
  SHOPPING: 15,
  HELP: 10,
  DOCUMENT: 8,
  QUEUE: 15,
  OTHER: 10,
}

const tagFeeRules: Array<{ keywords: string[]; fee: number; label: string }> = [
  { keywords: ['大件', '搬家'], fee: 2, label: '大件/搬运 +2 元' },
  { keywords: ['需排队', '排队'], fee: 1.5, label: '需要排队 +1.5 元' },
  { keywords: ['需垫付', '垫付'], fee: 1, label: '可能垫付 +1 元' },
  { keywords: ['指定店铺'], fee: 1, label: '指定店铺 +1 元' },
]

const expressBaseReward = 5

function roundMoney(value: number) {
  return Math.round(value * 10) / 10
}

function safeNumber(value: unknown, fallback = 0) {
  const numberValue = Number(value)
  return Number.isFinite(numberValue) ? numberValue : fallback
}

export function estimateRouteDurationMinutes(distanceMeters?: number) {
  const distance = Math.max(0, safeNumber(distanceMeters))
  if (!distance) return 0
  return Math.ceil(distance / 80)
}

export function formatRouteDistance(distanceMeters?: number) {
  const distance = safeNumber(distanceMeters)
  if (distance <= 0) return '未获取'
  if (distance >= 1000) return `${(distance / 1000).toFixed(2)} 公里`
  return `${Math.round(distance)} 米`
}

export function calculateRouteRewardEstimate(input: RouteEstimateInput): RouteRewardEstimate {
  const taskType = input.taskType || 'SEND'
  const routeDistance = Math.max(0, safeNumber(input.routeDistanceMeters))
  const routeDuration = Math.max(0, safeNumber(input.routeDurationMinutes))
  const handlingMinutes = handlingMinutesByType[taskType] ?? 10
  const estimatedMinutes = Math.max(1, Math.min(240, Math.ceil(routeDuration + handlingMinutes)))
  const backendSuggestedReward = safeNumber(input.backendSuggestedReward)
  const backendBaseReward = safeNumber(input.backendBaseReward)

  const billableDistance = Math.max(0, routeDistance - 500)
  const distanceFee = roundMoney(Math.ceil(billableDistance / 500) * 0.8)
  const durationFee = roundMoney(Math.max(0, Math.ceil((estimatedMinutes - 25) / 10) * 0.5))
  const tagText = String(input.tags || '')
  const tagFeeItems = tagFeeRules.filter((rule) => rule.keywords.some((keyword) => tagText.includes(keyword)))
  const urgentFee = input.isUrgent && taskType !== 'EXPRESS' ? 1.5 : 0
  const tagFee = roundMoney(tagFeeItems.reduce((sum, item) => sum + item.fee, 0) + urgentFee)
  const taskBaseReward = taskType === 'EXPRESS' ? expressBaseReward : 0
  const localEstimate = roundMoney(taskBaseReward + distanceFee + durationFee + tagFee)
  let suggestedBeforeCap = localEstimate
  if (taskType === 'EXPRESS' && backendSuggestedReward > 0) {
    suggestedBeforeCap = backendSuggestedReward
  }
  const suggestedReward = roundMoney(Math.max(0.5, Math.min(200, suggestedBeforeCap)))

  const detailItems = [
    `路线距离 ${formatRouteDistance(routeDistance)}，导航约 ${Math.ceil(routeDuration || 0)} 分钟`,
    `系统预计耗时：导航 ${Math.ceil(routeDuration || 0)} 分钟 + 处理预留 ${handlingMinutes} 分钟 = ${estimatedMinutes} 分钟`,
  ]
  if (distanceFee > 0) detailItems.push(`距离补贴 +${distanceFee} 元`)
  if (durationFee > 0) detailItems.push(`耗时补贴 +${durationFee} 元`)
  if (urgentFee > 0) detailItems.push('加急任务 +1.5 元')
  if (backendBaseReward > 0) detailItems.push(`系统基准 ${backendBaseReward} 元`)
  if (taskType === 'EXPRESS') {
    detailItems.push(`急送基础价 +${expressBaseReward} 元`)
    detailItems.push('1对1急送接单后不可叠单')
  }
  detailItems.push(...tagFeeItems.map((item) => item.label))

  return {
    suggestedReward,
    estimatedMinutes,
    distanceFee,
    durationFee,
    tagFee,
    detailItems,
  }
}
