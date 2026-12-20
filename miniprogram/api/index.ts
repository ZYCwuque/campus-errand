import { getApiBaseUrl, http } from './request'
import type {
  Announcement,
  CreditScoreLog,
  CommonAddress,
  CampusLocation,
  Dashboard,
  Dispute,
  DisputeDetail,
  ErrandOrder,
  LoginUser,
  MapGeocode,
  MapRoute,
  NotificationItem,
  OperationLogItem,
  OrderAttachment,
  OrderMessage,
  OrderCreatePayload,
  OrderStatusLog,
  PageResult,
  Rating,
  DateCountPoint,
  NameValuePoint,
  RunnerRankingItem,
  RunnerEligibility,
  RewardSuggestion,
  WalletFlowPoint,
  WalletTransaction,
} from './types'

export type {
  Announcement,
  CreditScoreLog,
  CommonAddress,
  CampusLocation,
  Dashboard,
  Dispute,
  DisputeDetail,
  ErrandOrder,
  LoginUser,
  MapGeocode,
  MapRoute,
  NotificationItem,
  OperationLogItem,
  OrderAttachment,
  OrderMessage,
  OrderCreatePayload,
  OrderStatusLog,
  PageResult,
  Rating,
  DateCountPoint,
  NameValuePoint,
  RunnerRankingItem,
  RunnerEligibility,
  RewardSuggestion,
  SummaryItem,
  WalletFlowPoint,
  WalletTransaction,
} from './types'

// ---- 认证 ----
export function geocodeAddress(address: string, city = '南昌') {
  return http.get<MapGeocode>('/map/geocode', { address, city })
}

export function fetchBicyclingRoute(params: {
  originLat: number
  originLng: number
  destinationLat: number
  destinationLng: number
}) {
  return http.get<MapRoute>('/map/bicycling-route', params)
}

export function login(payload: { username: string; password: string }) {
  return http.post<LoginUser>('/auth/login', payload)
}

export function register(payload: {
  username: string; password: string; nickname: string
  role: string; phone?: string; studentNo?: string
}) {
  return http.post<LoginUser>('/auth/register', payload)
}

// ---- 用户 ----
export function fetchUser(id: number) {
  return http.get<LoginUser>(`/users/${id}`)
}

export function updateProfile(id: number, payload: {
  nickname?: string; phone?: string; studentNo?: string
}) {
  return http.put<LoginUser>(`/users/${id}/profile`, payload)
}

export function rechargeWallet(id: number, amount: number) {
  return http.post<LoginUser>(`/users/${id}/recharge`, { amount })
}

export function withdrawWallet(id: number, amount: number) {
  return http.post<LoginUser>(`/users/${id}/withdraw`, { amount })
}

export function fetchWalletTransactions(id: number) {
  return http.get<WalletTransaction[]>(`/users/${id}/wallet-transactions`)
}

export function fetchCreditScoreLogs(id: number) {
  return http.get<CreditScoreLog[]>(`/users/${id}/credit-score-logs`)
}

// ---- 通知 ----
export function fetchNotifications(page = 1, size = 10) {
  return http.get<PageResult<NotificationItem>>('/notifications', { page, size })
}

export function fetchNotificationUnreadCount() {
  return http.get<{ count: number }>('/notifications/unread-count')
}

export function readNotification(id: number) {
  return http.post<void>(`/notifications/${id}/read`)
}

export function readAllNotifications() {
  return http.post<void>('/notifications/read-all')
}
// ---- 联系客服 ----
export function contactAdmin(payload: { type: string; content: string }) {
  return http.post<void>('/notifications/contact', payload)
}


// ---- 跑腿员 ----
export function fetchRunnerEligibility() {
  return http.get<RunnerEligibility>('/runners/me/eligibility')
}

export function fetchRunnerOrderEligibility(orderId: number, runnerLocation?: { latitude: number; longitude: number }) {
  return http.get<RunnerEligibility>(`/runners/me/orders/${orderId}/eligibility`, runnerLocation
    ? { runnerLatitude: runnerLocation.latitude, runnerLongitude: runnerLocation.longitude }
    : undefined)
}

// ---- 订单 ----
export function fetchOrders(params: Record<string, unknown>) {
  return http.get<PageResult<ErrandOrder>>('/orders', params)
}

export function fetchOrderDetail(id: number) {
  return http.get<ErrandOrder>(`/orders/${id}`)
}

export function createOrder(payload: OrderCreatePayload) {
  return http.post<ErrandOrder>('/orders', payload)
}

export function fetchRewardSuggestion(payload: {
  taskType?: string
  estimatedMinutes?: number
  isUrgent?: number
  tags?: string
  pickupLocationId?: number
  deliveryLocationId?: number
  distanceMeters?: number
}) {
  return http.post<RewardSuggestion>('/orders/reward-suggestion', payload)
}

export function acceptOrder(id: number, operatorId: number, location?: { latitude: number; longitude: number }) {
  return http.post<ErrandOrder>(`/orders/${id}/accept`, {
    operatorId,
    remark: '跑腿员接单',
    runnerLatitude: location?.latitude,
    runnerLongitude: location?.longitude,
  })
}

export function cancelOrder(id: number, operatorId: number, remark?: string) {
  return http.post<ErrandOrder>(`/orders/${id}/cancel`, { operatorId, remark: remark || '取消订单' })
}

export function pickupOrder(id: number, operatorId: number, remark = '已取到物品') {
  return http.post<ErrandOrder>(`/orders/${id}/pickup`, { operatorId, remark })
}

export function deliverOrder(id: number, operatorId: number, remark = '已送达目的地') {
  return http.post<ErrandOrder>(`/orders/${id}/deliver`, { operatorId, remark })
}

export function completeOrder(id: number, operatorId: number) {
  return http.post<ErrandOrder>(`/orders/${id}/complete`, { operatorId, remark: '确认完成' })
}

export function rateOrder(orderId: number, payload: {
  fromUserId: number; toUserId: number; score: number; content: string
}) {
  return http.post<Rating>(`/orders/${orderId}/ratings`, payload)
}

export function fetchOrderRatings(orderId: number) {
  return http.get<Rating[]>(`/orders/${orderId}/ratings`)
}

export function disputeOrder(orderId: number, payload: {
  initiatorId: number; reason: string
}) {
  return http.post<Dispute>(`/orders/${orderId}/disputes`, payload)
}

export function fetchOrderDisputes(orderId: number) {
  return http.get<Dispute[]>(`/orders/${orderId}/disputes`)
}

export function fetchOrderStatusLogs(orderId: number) {
  return http.get<OrderStatusLog[]>(`/orders/${orderId}/logs`)
}

// ---- 附件 ----
export function uploadOrderAttachment(
  orderId: number,
  type: OrderAttachment['type'],
  filePath: string,
) {
  return http.upload<OrderAttachment>(`/orders/${orderId}/attachments`, filePath, { type })
}

export function fetchOrderAttachments(orderId: number) {
  return http.get<OrderAttachment[]>(`/orders/${orderId}/attachments`)
}

export function downloadOrderAttachment(orderId: number, attachmentId: number) {
  const token = uni.getStorageSync('token')
  let currentUserId = ''
  const currentUserRaw = uni.getStorageSync('currentUser')
  if (currentUserRaw) {
    try { currentUserId = String(JSON.parse(currentUserRaw)?.id || '') } catch {}
  }
  return new Promise<string>((resolve, reject) => {
    uni.downloadFile({
      url: `${getApiBaseUrl()}/orders/${orderId}/attachments/${attachmentId}/content`,
      header: {
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(currentUserId ? { 'X-User-Id': currentUserId } : {}),
      },
      success: (res) => {
        if (res.statusCode === 200 && res.tempFilePath) resolve(res.tempFilePath)
        else reject(new Error(`凭证图片加载失败(${res.statusCode})`))
      },
      fail: () => reject(new Error('凭证图片加载失败')),
    })
  })
}

export function fetchOrderMessages(orderId: number, params: { page?: number; size?: number; afterId?: number } = {}) {
  return http.get<PageResult<OrderMessage>>(`/orders/${orderId}/messages`, { page: params.page || 1, size: params.size || 50, afterId: params.afterId })
}

export function sendOrderMessage(orderId: number, payload: { receiverId?: number; content: string; messageType?: string }) {
  return http.post<OrderMessage>(`/orders/${orderId}/messages`, payload)
}

export function readOrderMessages(orderId: number) {
  return http.post<void>(`/orders/${orderId}/messages/read`)
}

// ---- 顺路加带 ----
export function fetchOrderAddOns(orderId: number) {
  return http.get<import('./types').OrderAddOnRequest[]>(`/orders/${orderId}/add-ons`)
}

export function createOrderAddOn(orderId: number, payload: import('./types').OrderAddOnPayload) {
  return http.post<import('./types').OrderAddOnRequest>(`/orders/${orderId}/add-ons`, payload)
}

export function handleOrderAddOn(orderId: number, addOnId: number, action: 'ACCEPTED' | 'REJECTED' | 'CANCELED', remark?: string) {
  return http.post<import('./types').OrderAddOnRequest>(`/orders/${orderId}/add-ons/${addOnId}/handle`, { action, remark })
}

// ---- 校园地点 ----
export function fetchLocations() {
  return http.get<CampusLocation[]>('/locations')
}

export function fetchEnabledLocations() {
  return http.get<CampusLocation[]>('/locations/enabled')
}

export function fetchAdminLocations() {
  return http.get<CampusLocation[]>('/admin/locations')
}

export function createLocation(payload: Partial<CampusLocation>) {
  return http.post<CampusLocation>('/admin/locations', payload)
}

export function updateLocation(id: number, payload: Partial<CampusLocation>) {
  return http.put<CampusLocation>(`/admin/locations/${id}`, payload)
}

export function deleteLocation(id: number) {
  return http.delete<void>(`/admin/locations/${id}`)
}

// ---- 常用地址 ----
export function fetchCommonAddresses() {
  return http.get<CommonAddress[]>('/addresses')
}

export function createCommonAddress(payload: {
  name: string; address: string
  contactName?: string; contactPhone?: string
  remark?: string; isDefault?: number
}) {
  return http.post<CommonAddress>('/addresses', payload)
}

export function updateCommonAddress(id: number, payload: {
  name: string; address: string
  contactName?: string; contactPhone?: string
  remark?: string; isDefault?: number
}) {
  return http.put<CommonAddress>(`/addresses/${id}`, payload)
}

export function deleteCommonAddress(id: number) {
  return http.delete<void>(`/addresses/${id}`)
}

export function setDefaultCommonAddress(id: number) {
  return http.post<void>(`/addresses/${id}/default`)
}

// ---- 管理员 ----
export function fetchDashboard() {
  return http.get<Dashboard>('/admin/dashboard')
}

export function fetchAdminUsers() {
  return http.get<LoginUser[]>('/admin/users')
}

export function fetchAnnouncements() {
  return http.get<Announcement[]>('/admin/announcements')
}

export function createAnnouncement(payload: {
  title: string; content: string; visible?: number
}) {
  return http.post<Announcement>('/admin/announcements', payload)
}

export function updateUserStatus(id: number, status: string) {
  return http.post<void>(`/admin/users/${id}/status`, { status })
}

export function updateAdminUser(id: number, payload: Partial<LoginUser>) {
  return http.put<LoginUser>(`/admin/users/${id}`, payload)
}

export function fetchDisputes() {
  return http.get<Dispute[]>('/admin/disputes')
}

export function fetchDisputeDetail(id: number) {
  return http.get<DisputeDetail>(`/admin/disputes/${id}`)
}

export function resolveDispute(id: number, adminResult: string) {
  return http.post<void>(`/admin/disputes/${id}/resolve`, { adminResult })
}

export function fetchOrderTrend(days = 7) {
  return http.get<DateCountPoint[]>('/admin/statistics/order-trend', { days })
}

export function fetchTaskTypeStats() {
  return http.get<NameValuePoint[]>('/admin/statistics/task-type')
}

export function fetchOrderStatusStats() {
  return http.get<NameValuePoint[]>('/admin/statistics/order-status')
}

export function fetchDisputeStatusStats() {
  return http.get<NameValuePoint[]>('/admin/statistics/dispute-status')
}

export function fetchRunnerRanking(limit = 5) {
  return http.get<RunnerRankingItem[]>('/admin/statistics/runner-ranking', { limit })
}

export function fetchWalletFlow(days = 7) {
  return http.get<WalletFlowPoint[]>('/admin/statistics/wallet-flow', { days })
}

export function fetchOperationLogs(params: {
  page?: number; size?: number
  action?: string; operatorRole?: string
  keyword?: string; startTime?: string; endTime?: string
}) {
  return http.get<PageResult<OperationLogItem>>('/admin/operation-logs', params)
}
