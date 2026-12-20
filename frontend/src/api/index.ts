import axios from 'axios'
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
  MapRoute,
  NotificationItem,
  OperationLogItem,
  OrderAttachment,
  OrderAddOnPayload,
  OrderAddOnRequest,
  OrderCreatePayload,
  OrderMessage,
  OrderMessagePayload,
  OrderStatusLog,
  PageResult,
  Rating,
  RunnerLocation,
  RunnerLocationPayload,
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
  MapRoute,
  NotificationItem,
  OperationLogItem,
  OrderAttachment,
  OrderAddOnPayload,
  OrderAddOnRequest,
  OrderCreatePayload,
  OrderMessage,
  OrderMessagePayload,
  OrderStatusLog,
  PageResult,
  Rating,
  RunnerLocation,
  RunnerLocationPayload,
  DateCountPoint,
  NameValuePoint,
  RunnerRankingItem,
  RunnerEligibility,
  RewardSuggestion,
  SummaryItem,
  WalletFlowPoint,
  WalletTransaction,
} from './types'

/**
 * 前端接口统一出口。
 *
 * 这里集中封装 axios、token 自动携带、后端 ApiResponse 解包和所有业务接口函数。
 * 页面组件只调用这些函数，不直接拼接 axios 请求，便于后续统一调整接口地址或错误处理。
 */
const apiBaseUrl = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api'

/** 获取附件/文件的完整访问 URL（自动拼接当前 API 基地址的 origin） */
export function getAttachmentUrl(fileUrl: string): string {
  if (!fileUrl) return ''
  if (fileUrl.startsWith('http')) return fileUrl
  const base = apiBaseUrl.replace(/\/api\/?$/, '')
  return `${base}${fileUrl}`
}

const http = axios.create({
  baseURL: apiBaseUrl,
  timeout: 10000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers = config.headers || {}
    config.headers.Authorization = `Bearer ${token}`
  }
  const currentUserRaw = localStorage.getItem('currentUser')
  if (currentUserRaw) {
    try {
      const currentUser = JSON.parse(currentUserRaw)
      if (currentUser?.id) {
        config.headers = config.headers || {}
        config.headers['X-User-Id'] = String(currentUser.id)
      }
    } catch {}
  }
  return config
})

interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

async function unwrap<T>(promise: Promise<{ data: ApiResponse<T> }>) {
  // 后端统一返回 code/message/data；非 200 业务码直接转成 Error 交给页面提示。
  const response = await promise
  if (response.data.code !== 200) {
    throw new Error(response.data.message)
  }
  return response.data.data
}

export function login(payload: { username: string; password: string }) {
  return unwrap<LoginUser>(http.post('/auth/login', payload))
}

export function register(payload: { username: string; password: string; nickname: string; role: string; phone?: string; studentNo?: string }) {
  return unwrap<LoginUser>(http.post('/auth/register', payload))
}

export function fetchUser(id: number) {
  return unwrap<LoginUser>(http.get(`/users/${id}`))
}

export function updateProfile(id: number, payload: { nickname?: string; phone?: string; studentNo?: string }) {
  return unwrap<LoginUser>(http.put(`/users/${id}/profile`, payload))
}

export function rechargeWallet(id: number, amount: number) {
  return unwrap<LoginUser>(http.post(`/users/${id}/recharge`, { amount }))
}

export function withdrawWallet(id: number, amount: number) {
  return unwrap<LoginUser>(http.post(`/users/${id}/withdraw`, { amount }))
}

export function fetchWalletTransactions(id: number) {
  return unwrap<WalletTransaction[]>(http.get(`/users/${id}/wallet-transactions`))
}

export function fetchCreditScoreLogs(id: number) {
  return unwrap<CreditScoreLog[]>(http.get(`/users/${id}/credit-score-logs`))
}

export function fetchNotifications(page = 1, size = 10) {
  return unwrap<PageResult<NotificationItem>>(http.get('/notifications', { params: { page, size } }))
}

export function fetchNotificationUnreadCount() {
  return unwrap<{ count: number }>(http.get('/notifications/unread-count'))
}

export function fetchRunnerEligibility() {
  return unwrap<RunnerEligibility>(http.get('/runners/me/eligibility'))
}

export function fetchRunnerOrderEligibility(orderId: number, runnerLocation?: { latitude: number; longitude: number }) {
  return unwrap<RunnerEligibility>(http.get(`/runners/me/orders/${orderId}/eligibility`, {
    params: runnerLocation
      ? { runnerLatitude: runnerLocation.latitude, runnerLongitude: runnerLocation.longitude }
      : undefined,
  }))
}

export function readNotification(id: number) {
  return unwrap<void>(http.post(`/notifications/${id}/read`))
}

export function readAllNotifications() {
  return unwrap<void>(http.post('/notifications/read-all'))
}

export function fetchOrders(params: Record<string, unknown>) {
  return unwrap<PageResult<ErrandOrder>>(http.get('/orders', { params }))
}

export function fetchOrderDetail(id: number) {
  return unwrap<ErrandOrder>(http.get(`/orders/${id}`))
}

export function createOrder(payload: OrderCreatePayload) {
  return unwrap<ErrandOrder>(http.post('/orders', payload))
}

export function fetchRewardSuggestion(payload: {
  taskType?: string
  estimatedMinutes?: number
  distanceMeters?: number
  durationSeconds?: number
  isUrgent?: number
  tags?: string
  pickupLocationId?: number
  deliveryLocationId?: number
}) {
  return unwrap<RewardSuggestion>(http.post('/orders/reward-suggestion', payload))
}

export function acceptOrder(id: number, operatorId: number, runnerLocation?: { latitude: number; longitude: number }) {
  return unwrap<ErrandOrder>(http.post(`/orders/${id}/accept`, {
    operatorId,
    remark: '跑腿员接单',
    runnerLatitude: runnerLocation?.latitude,
    runnerLongitude: runnerLocation?.longitude,
  }))
}

export function pickupOrder(id: number, operatorId: number, remark = '已取到物品') {
  return unwrap<ErrandOrder>(http.post(`/orders/${id}/pickup`, { operatorId, remark }))
}

export function deliverOrder(id: number, operatorId: number, remark = '已送达目的地') {
  return unwrap<ErrandOrder>(http.post(`/orders/${id}/deliver`, { operatorId, remark }))
}

export function completeOrder(id: number, operatorId: number) {
  return unwrap<ErrandOrder>(http.post(`/orders/${id}/complete`, { operatorId, remark: '确认完成' }))
}

export function addOrderStatusNote(id: number, remark: string) {
  return unwrap<void>(http.post(`/orders/${id}/status-note`, { remark }))
}

export function cancelOrder(id: number, operatorId: number, reason: string) {
  return unwrap<ErrandOrder>(http.post(`/orders/${id}/cancel`, { operatorId, remark: reason }))
}

export function rateOrder(id: number, payload: { fromUserId: number; toUserId: number; score: number; content: string }) {
  return unwrap<void>(http.post(`/orders/${id}/ratings`, payload))
}

export function disputeOrder(id: number, payload: { initiatorId: number; reason: string }) {
  return unwrap<void>(http.post(`/orders/${id}/disputes`, payload))
}

export function fetchOrderDisputes(id: number) {
  return unwrap<Dispute[]>(http.get(`/orders/${id}/disputes`))
}

export function fetchOrderLogs(id: number) {
  return unwrap<OrderStatusLog[]>(http.get(`/orders/${id}/logs`))
}

export function fetchRunnerLocation(orderId: number) {
  return unwrap<RunnerLocation | null>(http.get(`/orders/${orderId}/runner-location`))
}

export function reportRunnerLocation(orderId: number, payload: RunnerLocationPayload) {
  return unwrap<RunnerLocation>(http.post(`/orders/${orderId}/runner-location`, payload))
}

export function fetchOrderMessages(orderId: number, params: { page?: number; size?: number; afterId?: number } = {}) {
  return unwrap<PageResult<OrderMessage>>(http.get(`/orders/${orderId}/messages`, { params }))
}

export function sendOrderMessage(orderId: number, payload: OrderMessagePayload) {
  return unwrap<OrderMessage>(http.post(`/orders/${orderId}/messages`, payload))
}

export function markOrderMessagesRead(orderId: number) {
  return unwrap<void>(http.post(`/orders/${orderId}/messages/read`))
}

export function fetchOrderAddOns(orderId: number) {
  return unwrap<OrderAddOnRequest[]>(http.get(`/orders/${orderId}/add-ons`))
}

export function createOrderAddOn(orderId: number, payload: OrderAddOnPayload) {
  return unwrap<OrderAddOnRequest>(http.post(`/orders/${orderId}/add-ons`, payload))
}

export function handleOrderAddOn(orderId: number, addOnId: number, action: 'ACCEPTED' | 'REJECTED' | 'CANCELED', remark?: string) {
  return unwrap<OrderAddOnRequest>(http.post(`/orders/${orderId}/add-ons/${addOnId}/handle`, { action, remark }))
}

export function fetchRatings(id: number) {
  return unwrap<Rating[]>(http.get(`/orders/${id}/ratings`))
}

export function fetchDashboard() {
  return unwrap<Dashboard>(http.get('/admin/dashboard'))
}

export function fetchAdminUsers() {
  return unwrap<LoginUser[]>(http.get('/admin/users'))
}

export function fetchAnnouncements() {
  return unwrap<Announcement[]>(http.get('/admin/announcements'))
}

export function createAnnouncement(payload: { title: string; content: string; visible?: number }) {
  return unwrap<Announcement>(http.post('/admin/announcements', payload))
}

export function updateUserStatus(id: number, status: string) {
  return unwrap<void>(http.post(`/admin/users/${id}/status`, { status }))
}

export function updateAdminUser(id: number, payload: Partial<LoginUser>) {
  return unwrap<LoginUser>(http.put(`/admin/users/${id}`, payload))
}

export function fetchDisputes() {
  return unwrap<Dispute[]>(http.get('/admin/disputes'))
}

export function fetchDisputeDetail(id: number) {
  return unwrap<DisputeDetail>(http.get(`/admin/disputes/${id}`))
}

export function resolveDispute(id: number, adminResult: string) {
  return unwrap<void>(http.post(`/admin/disputes/${id}/resolve`, { adminResult }))
}

export function fetchOrderTrend(days = 7) {
  return unwrap<DateCountPoint[]>(http.get('/admin/statistics/order-trend', { params: { days } }))
}

export function fetchTaskTypeStats() {
  return unwrap<NameValuePoint[]>(http.get('/admin/statistics/task-type'))
}

export function fetchOrderStatusStats() {
  return unwrap<NameValuePoint[]>(http.get('/admin/statistics/order-status'))
}

export function fetchDisputeStatusStats() {
  return unwrap<NameValuePoint[]>(http.get('/admin/statistics/dispute-status'))
}

export function fetchRunnerRanking(limit = 5) {
  return unwrap<RunnerRankingItem[]>(http.get('/admin/statistics/runner-ranking', { params: { limit } }))
}

export function fetchWalletFlow(days = 7) {
  return unwrap<WalletFlowPoint[]>(http.get('/admin/statistics/wallet-flow', { params: { days } }))
}

export function fetchOperationLogs(params: {
  page?: number
  size?: number
  action?: string
  operatorRole?: string
  keyword?: string
  startTime?: string
  endTime?: string
}) {
  return unwrap<PageResult<OperationLogItem>>(http.get('/admin/operation-logs', { params }))
}

export function uploadOrderAttachment(orderId: number, type: OrderAttachment['type'], file: File) {
  const formData = new FormData()
  formData.append('type', type)
  formData.append('file', file)
  return unwrap<OrderAttachment>(http.post(`/orders/${orderId}/attachments`, formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  }))
}

export function fetchOrderAttachments(orderId: number) {
  return unwrap<OrderAttachment[]>(http.get(`/orders/${orderId}/attachments`))
}

function toApiRequestPath(url: string) {
  const rawUrl = url.trim()
  if (!rawUrl) return rawUrl
  try {
    const parsed = new URL(rawUrl)
    return `${parsed.pathname}${parsed.search}`.replace(/^\/api(?=\/)/, '')
  } catch {
    const path = rawUrl.startsWith('/') ? rawUrl : `/${rawUrl}`
    return path.replace(/^\/api(?=\/)/, '')
  }
}

export async function fetchOrderAttachmentContent(fileUrl: string) {
  const response = await http.get<Blob>(toApiRequestPath(fileUrl), { responseType: 'blob' })
  return response.data
}

export function fetchBicyclingRoute(params: {
  originLat: number
  originLng: number
  destinationLat: number
  destinationLng: number
}) {
  return unwrap<MapRoute>(http.get('/map/bicycling-route', { params }))
}

export function fetchCommonAddresses() {
  return unwrap<CommonAddress[]>(http.get('/addresses'))
}

export function fetchLocations() {
  return unwrap<CampusLocation[]>(http.get('/locations'))
}

export function fetchEnabledLocations() {
  return unwrap<CampusLocation[]>(http.get('/locations/enabled'))
}

export function fetchAdminLocations() {
  return unwrap<CampusLocation[]>(http.get('/admin/locations'))
}

export function createLocation(payload: Partial<CampusLocation>) {
  return unwrap<CampusLocation>(http.post('/admin/locations', payload))
}

export function updateLocation(id: number, payload: Partial<CampusLocation>) {
  return unwrap<CampusLocation>(http.put(`/admin/locations/${id}`, payload))
}

export function deleteLocation(id: number) {
  return unwrap<void>(http.delete(`/admin/locations/${id}`))
}

export function enableLocation(id: number) {
  return unwrap<void>(http.post(`/admin/locations/${id}/enable`))
}

export function disableLocation(id: number) {
  return unwrap<void>(http.post(`/admin/locations/${id}/disable`))
}

export function createCommonAddress(payload: {
  name: string
  address: string
  contactName?: string
  contactPhone?: string
  remark?: string
  isDefault?: number
}) {
  return unwrap<CommonAddress>(http.post('/addresses', payload))
}

export function updateCommonAddress(id: number, payload: {
  name: string
  address: string
  contactName?: string
  contactPhone?: string
  remark?: string
  isDefault?: number
}) {
  return unwrap<CommonAddress>(http.put(`/addresses/${id}`, payload))
}

export function deleteCommonAddress(id: number) {
  return unwrap<void>(http.delete(`/addresses/${id}`))
}

export function setDefaultCommonAddress(id: number) {
  return unwrap<void>(http.post(`/addresses/${id}/default`))
}
