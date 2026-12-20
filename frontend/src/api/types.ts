/**
 * 当前登录用户信息。
 *
 * 后端会对手机号、学号等敏感字段按权限脱敏；token 用于后续接口认证。
 */
export interface LoginUser {
  id: number
  username: string
  nickname: string
  role: string
  phone: string
  studentNo?: string
  walletBalance: number
  frozenAmount: number
  creditScore: number
  token?: string
  status?: string
}

/**
 * 跑腿订单详情。
 *
 * 同时包含文本地址和校园地点字典字段，以兼容旧订单和新地点筛选。
 */
export interface ErrandOrder {
  id: number
  orderNo: string
  requesterId: number
  runnerId?: number
  type: string
  title: string
  pickupLocationId?: number
  pickupLocationName?: string
  pickupLocationType?: string
  pickupLocationArea?: string
  pickupAddress: string
  pickupLatitude?: number
  pickupLongitude?: number
  deliveryLocationId?: number
  deliveryLocationName?: string
  deliveryLocationType?: string
  deliveryLocationArea?: string
  deliveryAddress: string
  deliveryLatitude?: number
  deliveryLongitude?: number
  itemDesc: string
  fee: number
  suggestedReward?: number
  estimatedMinutes: number
  deadline?: string
  status: string
  remark: string
  isUrgent?: number
  tags?: string
  isTimeout?: number
  timeoutAt?: string
  timeoutReason?: string
  cancelReason?: string
  cancelBy?: number
  cancelRole?: string
  cancelAt?: string
  lastStatusTime?: string
  createTime?: string
}

/**
 * 后端分页返回结构。
 */
export interface PageResult<T> {
  records: T[]
  total: number
  size: number
  current: number
}

/**
 * 发布订单请求参数。
 *
 * requesterId 保留是为了兼容旧前端结构，后端实际会以 token 中的学生身份创建订单。
 */
export interface OrderCreatePayload {
  requesterId: number
  type: string
  title: string
  pickupLocationId?: number
  pickupAddress: string
  pickupLatitude?: number
  pickupLongitude?: number
  deliveryLocationId?: number
  deliveryAddress: string
  deliveryLatitude?: number
  deliveryLongitude?: number
  itemDesc?: string
  fee: number
  suggestedReward?: number
  estimatedMinutes: number
  deadline?: string
  remark?: string
  isUrgent?: number
  tags?: string
}

/**
 * 管理员首页统计数据。
 */
export interface Dashboard {
  userCount: number
  orderCount: number
  pendingOrderCount: number
  completedOrderCount: number
  disputeCount: number
  timeoutOrderCount?: number
}

/**
 * 钱包流水记录。
 */
export interface WalletTransaction {
  id: number
  userId: number
  orderId?: number
  type: string
  amount: number
  balanceAfter: number
  remark: string
  createTime: string
}

/**
 * 信用分变动记录。
 */
export interface CreditScoreLog {
  id: number
  userId: number
  orderId?: number
  changeValue: number
  scoreAfter: number
  reason: string
  createTime: string
}

export interface Announcement {
  id: number
  title: string
  content: string
  visible: number
  publishTime: string
}

/**
 * 订单状态轨迹。
 *
 * fromStatus 与 toStatus 相同表示轻量沟通备注，不代表状态真的发生变化。
 */
export interface OrderStatusLog {
  id: number
  orderId: number
  fromStatus: string
  toStatus: string
  operatorId: number
  remark: string
  createTime: string
}

export interface RunnerLocation {
  id: number
  orderId: number
  runnerId: number
  latitude: number
  longitude: number
  accuracy: number
  source: string
  lastReportTime: string
  updatedAt?: string
}

export interface RunnerLocationPayload {
  latitude: number
  longitude: number
  accuracy?: number
  source?: string
}

export interface OrderMessage {
  id: number
  orderId: number
  senderId: number
  receiverId: number
  content: string
  messageType: 'TEXT' | 'SYSTEM' | 'QUICK'
  isRead: number
  readAt?: string
  createdAt: string
}

export interface OrderMessagePayload {
  content: string
  messageType?: 'TEXT' | 'QUICK'
  receiverId?: number
}

export interface OrderAddOnRequest {
  id: number
  orderId: number
  requesterId: number
  runnerId: number
  title: string
  content: string
  pickupAddress: string
  pickupLatitude?: number
  pickupLongitude?: number
  deliveryAddress: string
  deliveryLatitude?: number
  deliveryLongitude?: number
  extraFee: number
  status: 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CANCELED'
  createdAt: string
  handledAt?: string
}

export interface OrderAddOnPayload {
  title: string
  content: string
  pickupAddress: string
  pickupLatitude?: number
  pickupLongitude?: number
  deliveryAddress: string
  deliveryLatitude?: number
  deliveryLongitude?: number
  extraFee: number
  flexibleRoute?: boolean
}

export interface Rating {
  id: number
  orderId: number
  fromUserId: number
  toUserId: number
  score: number
  content: string
  createTime: string
}

export interface Dispute {
  id: number
  orderId: number
  initiatorId: number
  reason: string
  status: string
  adminResult: string
  createTime: string
}

/**
 * 管理员投诉详情聚合数据。
 */
export interface DisputeDetail {
  dispute: Dispute
  order: ErrandOrder | null
  requester: LoginUser | null
  runner: LoginUser | null
  suggestion: string
  attachments?: OrderAttachment[]
}

/**
 * 站内通知记录。
 */
export interface NotificationItem {
  id: number
  userId: number
  title: string
  content: string
  type: string
  relatedType?: string
  relatedId?: number
  isRead: number
  createTime: string
  readAt?: string
}

/**
 * 跑腿员接单资格状态。
 */
export interface RunnerEligibility {
  eligible: boolean
  reason: string
  ongoingOrderCount: number
  creditScore: number
  status: string
  routeCompatible?: boolean
  routeSummary?: string
  extraMinutes?: number
  totalEstimatedMinutes?: number
  firstOrderWillTimeout?: boolean
  routePreview?: string
}

export interface DateCountPoint {
  date: string
  count: number
}

export interface NameValuePoint {
  name: string
  value: number
}

export interface RunnerRankingItem {
  runnerId: number
  username: string
  nickname: string
  completedCount: number
  avgRating: number
  creditScore: number
}

export interface WalletFlowPoint {
  date: string
  income: number
  expense: number
}

/**
 * 用户常用地址。
 */
export interface CommonAddress {
  id: number
  userId: number
  name: string
  address: string
  contactName?: string
  contactPhone?: string
  remark?: string
  isDefault: number
  createTime?: string
  updateTime?: string
}

/**
 * 校园地点字典项。
 */
export interface CampusLocation {
  id: number
  name: string
  alias?: string
  type: string
  area?: string
  description?: string
  enabled: number
  sortOrder?: number
}

/**
 * 费用建议结果。
 */
export interface RewardSuggestion {
  suggestedReward: number
  baseReward: number
  detailItems: string[]
  message: string
}

/**
 * 高德骑行路线规划结果。
 */
export interface MapRoute {
  provider: string
  mode: string
  distanceMeters: number
  durationSeconds: number
  points: Array<{ latitude: number; longitude: number }>
}

/**
 * 管理员操作日志列表项。
 */
export interface OperationLogItem {
  id: number
  operatorId?: number
  operatorUsername: string
  operatorRole: string
  action: string
  targetType?: string
  targetId?: number
  detail: string
  ipAddress?: string
  createdAt: string
}

/**
 * 订单图片凭证附件。
 */
export interface OrderAttachment {
  id: number
  orderId: number
  userId: number
  type: 'PUBLISH_PROOF' | 'PICKUP_PROOF' | 'DELIVERY_PROOF' | 'DISPUTE_PROOF'
  fileName: string
  fileUrl: string
  fileSize: number
  contentType: string
  createdAt: string
}

/**
 * 首页/后台统计卡片数据。
 */
export interface SummaryItem {
  label: string
  value: string | number
  tone?: 'normal' | 'success' | 'warning' | 'danger'
}

/**
 * 左侧导航菜单项。
 */
export interface NavItem {
  index: string
  label: string
  icon: unknown
}
