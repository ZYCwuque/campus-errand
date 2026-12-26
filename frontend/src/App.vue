<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { UploadFile, UploadFiles } from 'element-plus'
import {
  acceptOrder,
  cancelOrder,
  completeOrder,
  addOrderStatusNote,
  createCommonAddress,
  createAnnouncement,
  createOrder,
  deleteCommonAddress,
  deliverOrder,
  disputeOrder,
  fetchAdminUsers,
  fetchAnnouncements,
  fetchCommonAddresses,
  fetchEnabledLocations,
  fetchCreditScoreLogs,
  fetchDashboard,
  fetchDisputeStatusStats,
  fetchDisputeDetail,
  fetchDisputes,
  fetchNotificationUnreadCount,
  fetchNotifications,
  fetchOperationLogs,
  fetchOrderDetail,
  fetchOrderDisputes,
  fetchOrderAttachments,
  fetchOrderLogs,
  fetchOrders,
  fetchOrderStatusStats,
  fetchOrderTrend,
  fetchRunnerEligibility,
  fetchRunnerOrderEligibility,
  fetchTaskTypeStats,
  fetchUser,
  fetchWalletTransactions,
  login,
  pickupOrder,
  readAllNotifications,
  readNotification,
  rateOrder,
  rechargeWallet,
  register,
  resolveDispute,
  setDefaultCommonAddress,
  updateCommonAddress,
  updateAdminUser,
  updateProfile,
  updateUserStatus,
  uploadOrderAttachment,
  withdrawWallet,
  type Announcement,
  type CreditScoreLog,
  type CommonAddress,
  type CampusLocation,
  type Dashboard,
  type Dispute,
  type ErrandOrder,
  type LoginUser,
  type NameValuePoint,
  type NotificationItem,
  type OperationLogItem,
  type OrderCreatePayload,
  type OrderAttachment,
  type RunnerEligibility,
  type SummaryItem,
  type WalletTransaction,
  type DateCountPoint,
} from './api'
import AppSidebar from './components/layout/AppSidebar.vue'
import AppTopbar from './components/layout/AppTopbar.vue'
import AnnouncementDialog from './components/dialog/AnnouncementDialog.vue'
import DisputeDialog from './components/dialog/DisputeDialog.vue'
import RatingDialog from './components/dialog/RatingDialog.vue'
import RechargeDialog from './components/dialog/RechargeDialog.vue'
import ResolveDisputeDialog from './components/dialog/ResolveDisputeDialog.vue'
import WithdrawDialog from './components/dialog/WithdrawDialog.vue'
import OrderDetailDrawer from './components/order/OrderDetailDrawer.vue'
import { useCurrentUser } from './composables/useCurrentUser'
import { useDialogs } from './composables/useDialogs'
import { useOrderActions } from './composables/useOrderActions'
import { useOrders } from './composables/useOrders'
import { navByRole, orderPresets } from './utils/constants'
import { formatMoney } from './utils/format'
import { OrderActionCancelledError } from './utils/orderActionGuard'
import { isHelpLikeOrder } from './utils/orderStatus'
import AdminDashboardView from './views/AdminDashboardView.vue'
import HomeView from './views/HomeView.vue'
import LoginView from './views/LoginView.vue'
import MyOrdersView from './views/MyOrdersView.vue'
import ProfileView from './views/ProfileView.vue'
import PublishOrderView from './views/PublishOrderView.vue'
import TaskPoolView from './views/TaskPoolView.vue'
import WalletView from './views/WalletView.vue'
import NotificationCenterView from './views/NotificationCenterView.vue'
import CommonAddressView from './views/CommonAddressView.vue'

interface RunnerPosition {
  latitude: number
  longitude: number
}

/**
 * 应用根组件。
 *
 * App.vue 现在主要承担“全局壳层”职责：
 * 1. 保存当前用户、当前页面 activeView 和跨页面共享数据；
 * 2. 统一加载订单、钱包、通知、管理员统计等公共数据；
 * 3. 将订单操作、弹窗提交、图片上传等动作连接到具体 view/component；
 * 4. 根据角色控制侧边栏菜单和首页工作台内容。
 */
const { currentUser, roleLabel, hasCreditScore, canPublish, setCurrentUser } = useCurrentUser()
const activeView = ref('home')
const publishInitialStep = ref(0)

// 跨页面共享数据：多个 view 会同时依赖这些集合，所以放在根组件统一拉取和刷新。
const orders = ref<ErrandOrder[]>([])
const walletRecords = ref<WalletTransaction[]>([])
const creditLogs = ref<CreditScoreLog[]>([])
const disputes = ref<Dispute[]>([])
const adminUsers = ref<LoginUser[]>([])
const announcements = ref<Announcement[]>([])
const orderDisputeMap = ref<Record<number, Dispute[]>>({})
const dashboard = ref<Dashboard | null>(null)
const loading = ref(false)
const loginMode = ref<'login' | 'register'>('login')
const orderKeyword = ref('')
const myStatusFilter = ref('')
const poolTypeFilter = ref('')
const poolTagFilter = ref('')
const poolUrgentOnly = ref(false)
const poolPickupLocationId = ref<number | ''>('')
const poolDeliveryLocationId = ref<number | ''>('')
const poolAreaFilter = ref('')
const poolLocationTypeFilter = ref('')
const adminDisputeFilter = ref('')
const adminUserKeyword = ref('')
const poolSort = ref('feeDesc')
const notificationUnreadCount = ref(0)
const notificationPage = ref(1)
const notificationSize = ref(10)
const notificationTotal = ref(0)
const notifications = ref<NotificationItem[]>([])
const notificationLoading = ref(false)
const runnerEligibility = ref<RunnerEligibility | null>(null)
const runnerOrderEligibilityMap = ref<Record<number, RunnerEligibility>>({})
const orderTrendStats = ref<DateCountPoint[]>([])
const taskTypeStats = ref<NameValuePoint[]>([])
const orderStatusStats = ref<NameValuePoint[]>([])
const disputeStatusStats = ref<NameValuePoint[]>([])
const commonAddresses = ref<CommonAddress[]>([])
const campusLocations = ref<CampusLocation[]>([])
const orderAttachments = ref<OrderAttachment[]>([])

// 图片上传采用“先选择文件，提交业务成功后再关联上传”的方式，避免订单创建失败但留下孤立附件。
const publishProofFiles = ref<File[]>([])
const disputeProofFiles = ref<File[]>([])
const actionProofDialog = reactive<{
  visible: boolean
  mode: 'pickup' | 'deliver'
  order: ErrandOrder | null
  files: File[]
}>({
  visible: false,
  mode: 'pickup',
  order: null,
  files: [],
})

function setPublishProofFiles(files: File[]) {
  publishProofFiles.value = files
}

function setDisputeProofFiles(files: File[]) {
  disputeProofFiles.value = files
}

function setActionProofFiles(files: Array<{ raw?: File }>) {
  actionProofDialog.files = files.map((item) => item.raw).filter((item): item is File => Boolean(item))
}

function onActionProofChange(_file: UploadFile, files: UploadFiles) {
  setActionProofFiles(files as Array<{ raw?: File }>)
}

function actionProofTitle() {
  const isHelp = isHelpLikeOrder(actionProofDialog.order)
  if (actionProofDialog.mode === 'pickup') return isHelp ? '开始处理' : '标记已取件'
  return isHelp ? '标记完成' : '标记已送达'
}

function actionProofAlertTitle() {
  const isHelp = isHelpLikeOrder(actionProofDialog.order)
  if (actionProofDialog.mode === 'pickup') return isHelp ? '可上传开始处理时的现场照片作为凭证' : '可上传取件照片作为凭证'
  return isHelp ? '可上传服务完成后的现场照片作为凭证' : '可上传送达照片作为凭证'
}

function completeConfirmContent(order: ErrandOrder) {
  return isHelpLikeOrder(order)
    ? '确认服务已经完成吗？确认后费用会结算给跑腿员。'
    : '确认后费用会结算给跑腿员，确定物品已经收到吗？'
}

const operationLogs = ref<OperationLogItem[]>([])
const operationLogLoading = ref(false)
const operationLogPage = ref(1)
const operationLogSize = ref(10)
const operationLogTotal = ref(0)
const operationLogAction = ref('')
const operationLogRole = ref('')
const operationLogKeyword = ref('')
const operationLogStartTime = ref('')
const operationLogEndTime = ref('')

const loginForm = reactive({
  username: 'student',
  password: '123456',
})

const registerForm = reactive({
  username: '',
  password: '123456',
  nickname: '',
  role: 'STUDENT',
  phone: '',
  studentNo: '',
})

const orderForm = reactive<OrderCreatePayload>({
  ...orderPresets[0],
  pickupLocationId: undefined,
  pickupAddress: '',
  deliveryLocationId: undefined,
  deliveryAddress: '',
})
if (orderForm.isUrgent === undefined) orderForm.isUrgent = 0
if (orderForm.tags === undefined) orderForm.tags = ''

const profileForm = reactive({
  nickname: '',
  phone: '',
  studentNo: '',
})

const {
  ratingDialog,
  disputeDialog,
  resolveDialog,
  rechargeDialog,
  withdrawDialog,
  announcementDialog,
  orderDetailDialog,
  disputeDetailDialog,
  openRating,
  openDispute,
  openResolve,
  resetDialogs,
} = useDialogs()

const { taskPool, myOrders, filteredMyOrders } = useOrders(
  orders,
  currentUser,
  orderKeyword,
  myStatusFilter,
  poolTypeFilter,
  poolTagFilter,
  poolUrgentOnly,
  poolSort,
  poolPickupLocationId,
  poolDeliveryLocationId,
  poolAreaFilter,
  poolLocationTypeFilter,
)
const { confirmAction, runAction, pendingOrderIds } = useOrderActions(refreshAfterOrderAction)
const actionProofPending = computed(() => Boolean(actionProofDialog.order && pendingOrderIds[actionProofDialog.order.id]))

onMounted(() => {
  if (currentUser.value) {
    activeView.value = defaultView(currentUser.value.role)
    void loadData()
  }
})

watch(
  () => taskPool.value.map((order) => order.id).join(','),
  () => {
    if (activeView.value === 'pool') void loadRunnerOrderEligibility()
  },
)

// 不同角色看到的菜单不同，避免学生/跑腿员进入无关后台页面。
const navItems = computed(() => {
  if (!currentUser.value) return []
  return navByRole[currentUser.value.role] || navByRole.STUDENT
})

// 首页待办完全从已有订单、钱包、信用分、投诉数据推导，不新增后端接口。
const homeTodos = computed<Array<{ title: string; type: 'warning' | 'info' | 'success' | 'error'; description?: string }>>(() => {
  if (!currentUser.value) return []
  const uid = currentUser.value.id
  if (currentUser.value.role === 'STUDENT') {
    const delivered = orders.value.filter((o) => o.requesterId === uid && o.status === 'DELIVERED').length
    const pending = orders.value.filter((o) => o.requesterId === uid && o.status === 'PENDING').length
    const disputed = orders.value.filter((o) => (o.requesterId === uid || o.runnerId === uid) && o.status === 'DISPUTED').length
    const lowBalance = Number(currentUser.value.walletBalance || 0) < 15
    const list: Array<{ title: string; type: 'warning' | 'info' | 'success' | 'error'; description?: string }> = []
    if (delivered > 0) list.push({ title: `有 ${delivered} 个订单等待你确认完成`, type: 'warning', description: '完成确认后将自动结算跑腿费用。' })
    if (pending > 0) list.push({ title: `有 ${pending} 个任务正在等待接单`, type: 'info', description: '你可以补充备注或取消不再需要的任务。' })
    if (disputed > 0) list.push({ title: `有 ${disputed} 条投诉正在处理中`, type: 'error', description: '请关注订单详情与管理员处理结果。' })
    if (lowBalance) list.push({ title: '钱包余额较低，建议充值', type: 'warning', description: '避免发布任务时冻结失败。' })
    return list
  }
  if (currentUser.value.role === 'RUNNER') {
    const accepted = orders.value.filter((o) => o.runnerId === uid && o.status === 'ACCEPTED').length
    const picked = orders.value.filter((o) => o.runnerId === uid && o.status === 'PICKED_UP').length
    const disputed = orders.value.filter((o) => (o.requesterId === uid || o.runnerId === uid) && o.status === 'DISPUTED').length
    const lowCredit = Number(currentUser.value.creditScore || 0) < 85
    const list: Array<{ title: string; type: 'warning' | 'info' | 'success' | 'error'; description?: string }> = []
    if (accepted > 0) list.push({ title: `有 ${accepted} 个订单待取件`, type: 'warning', description: '建议优先处理即将超时的订单。' })
    if (picked > 0) list.push({ title: `有 ${picked} 个订单待送达`, type: 'info', description: '送达后提醒学生尽快确认完成。' })
    if (disputed > 0) list.push({ title: `有 ${disputed} 条投诉正在处理中`, type: 'error', description: '请在订单详情查看投诉进展。' })
    if (lowCredit) list.push({ title: '信用分较低，请注意履约', type: 'warning', description: '准时取送和积极沟通有助于恢复信用。' })
    return list
  }
  const pendingDisputes = Number(dashboard.value?.disputeCount || 0)
  const disabledUsers = adminUsers.value.filter((user) => user.status === 'DISABLED').length
  const pendingOrders = Number(dashboard.value?.pendingOrderCount || 0)
  const timeoutOrders = Number(dashboard.value?.timeoutOrderCount || 0)
  const list: Array<{ title: string; type: 'warning' | 'info' | 'success' | 'error'; description?: string }> = []
  if (pendingDisputes > 0) list.push({ title: `有 ${pendingDisputes} 条投诉待处理`, type: 'error', description: '建议优先处理，避免用户长时间等待。' })
  if (disabledUsers > 0) list.push({ title: `当前有 ${disabledUsers} 个禁用用户`, type: 'warning', description: '可复核是否需要恢复账号。' })
  if (pendingOrders > 0) list.push({ title: `有 ${pendingOrders} 个订单待接单`, type: 'info', description: '平台当前需求活跃，注意发布公告引导。' })
  if (timeoutOrders > 0) list.push({ title: `有 ${timeoutOrders} 个超时订单待关注`, type: 'warning', description: '建议人工介入查看超时原因与处理进度。' })
  if (!list.length) list.push({ title: '平台状态稳定，当前无紧急待办', type: 'success' })
  return list
})

// 首页快捷入口也是角色化的：学生强调四类核心发布入口，跑腿员强调接单、收益和刷新。
const homeQuickActions = computed<Array<{ key: string; label: string; description: string; type?: 'primary' | 'success' | 'warning' | 'info' }>>(() => {
  if (!currentUser.value) return []
  if (currentUser.value.role === 'STUDENT') {
    return [
      { key: 'publish_fetch', label: '发布代取快递', description: '快递站、快递柜取件后送达' },
      { key: 'publish_send', label: '发布帮送', description: '取件后送达收件人手中' },
      { key: 'publish_express', label: '发布1对1急送', description: '专属优先配送，接单后不可叠单', type: 'warning' },
      { key: 'publish_food', label: '发布食堂代买', description: '常见代买需求一键创建' },
    ]
  }
  if (currentUser.value.role === 'RUNNER') {
    return [
      { key: 'goto_pool', label: '去任务大厅', description: '浏览并抢单当前可接任务' },
      { key: 'goto_mine', label: '查看我的任务', description: '处理待取件和待送达订单' },
      { key: 'goto_wallet', label: '收益提现', description: '查看结算流水并申请提现' },
      { key: 'refresh_data', label: '刷新任务', description: '立即获取最新订单状态' },
    ]
  }
  return [
    { key: 'goto_admin', label: '查看投诉处理', description: '进入管理总览处理平台工单' },
    { key: 'refresh_data', label: '刷新总览', description: '更新用户、订单与投诉统计' },
  ]
})

// 首页统计卡片，按角色展示最常用的运营指标。
const summaryCards = computed<SummaryItem[]>(() => {
  if (currentUser.value?.role === 'ADMIN') {
    return [
      { label: '用户数', value: dashboard.value?.userCount ?? '-' },
      { label: '订单数', value: dashboard.value?.orderCount ?? '-' },
      { label: '待接单', value: dashboard.value?.pendingOrderCount ?? '-' },
      { label: '超时订单', value: dashboard.value?.timeoutOrderCount ?? '-' },
      { label: '待处理投诉', value: dashboard.value?.disputeCount ?? '-' },
    ]
  }
  if (currentUser.value?.role === 'RUNNER') {
    const uid = currentUser.value.id
    const accepted = orders.value.filter((order) => order.runnerId === uid)
    const active = accepted.filter((order) => ['ACCEPTED', 'PICKED_UP', 'DELIVERED'].includes(order.status))
    return [
      { label: '可提现收益', value: formatMoney(currentUser.value.walletBalance) },
      { label: '累计接单', value: accepted.length },
      { label: '进行中', value: active.length },
      { label: '信用分', value: currentUser.value.creditScore ?? '-' },
    ]
  }
  return [
    { label: '钱包余额', value: formatMoney(currentUser.value?.walletBalance) },
    { label: '冻结金额', value: formatMoney(currentUser.value?.frozenAmount) },
    { label: '我的任务', value: myOrders.value.length },
    { label: '信用分', value: currentUser.value?.creditScore ?? '-' },
  ]
})

const roleInsights = computed<SummaryItem[]>(() => {
  if (!currentUser.value || currentUser.value.role === 'ADMIN') return []
  if (currentUser.value.role === 'STUDENT') {
    const published = orders.value.filter((order) => order.requesterId === currentUser.value?.id)
    const completed = published.filter((order) => order.status === 'COMPLETED')
    const disputed = published.filter((order) => ['DISPUTED', 'DISPUTE_RESOLVED'].includes(order.status))
    const spent = completed.reduce((sum, order) => sum + Number(order.fee || 0), 0)
    return [
      { label: '累计发布', value: published.length, tone: 'normal' },
      { label: '已完成', value: completed.length, tone: 'success' },
      { label: '累计支出', value: formatMoney(spent), tone: 'normal' },
      { label: '投诉相关', value: disputed.length, tone: disputed.length ? 'danger' : 'normal' },
    ]
  }
  const accepted = orders.value.filter((order) => order.runnerId === currentUser.value?.id)
  const completed = accepted.filter((order) => order.status === 'COMPLETED')
  const active = accepted.filter((order) => ['ACCEPTED', 'PICKED_UP', 'DELIVERED'].includes(order.status))
  const earned = walletRecords.value
    .filter((record) => record.type === 'SETTLEMENT')
    .reduce((sum, record) => sum + Number(record.amount || 0), 0)
  return [
    { label: '累计接单', value: accepted.length, tone: 'normal' },
    { label: '进行中', value: active.length, tone: active.length ? 'warning' : 'normal' },
    { label: '已完成', value: completed.length, tone: 'success' },
    { label: '累计收益', value: formatMoney(earned), tone: 'success' },
  ]
})

function defaultView(role: string) {
  return role === 'ADMIN' ? 'admin' : 'home'
}

async function scrollWorkspaceToTop() {
  await nextTick()
  window.scrollTo({ top: 0, left: 0, behavior: 'auto' })
  document.querySelector('.workspace')?.scrollTo({ top: 0, left: 0, behavior: 'auto' })
}

function selectView(index: string) {
  // 切换页面时清空局部筛选条件，避免上一个页面的筛选影响新页面。
  if (index === 'publish') {
    publishInitialStep.value = 0
  }
  activeView.value = index
  orderKeyword.value = ''
  myStatusFilter.value = ''
  poolTypeFilter.value = ''
  poolTagFilter.value = ''
  poolUrgentOnly.value = false
  poolPickupLocationId.value = ''
  poolDeliveryLocationId.value = ''
  poolAreaFilter.value = ''
  poolLocationTypeFilter.value = ''
  poolSort.value = 'feeDesc'
  adminDisputeFilter.value = ''
  adminUserKeyword.value = ''
  if (index === 'notifications') {
    void loadNotifications()
  }
  void scrollWorkspaceToTop()
}

function resetPoolFilters() {
  orderKeyword.value = ''
  poolTypeFilter.value = ''
  poolTagFilter.value = ''
  poolUrgentOnly.value = false
  poolPickupLocationId.value = ''
  poolDeliveryLocationId.value = ''
  poolAreaFilter.value = ''
  poolLocationTypeFilter.value = ''
  poolSort.value = 'feeDesc'
}

function openPrimaryTaskView() {
  if (!currentUser.value) return
  selectView(currentUser.value.role === 'STUDENT' ? 'publish' : 'pool')
}

function syncProfileForm(user: LoginUser) {
  profileForm.nickname = user.nickname || ''
  profileForm.phone = user.phone || ''
  profileForm.studentNo = user.studentNo || ''
}

function buildOrderFormFromPreset(preset: typeof orderPresets[number]): OrderCreatePayload {
  const { name: _presetName, ...payload } = preset
  return {
    ...payload,
    requesterId: currentUser.value?.id ?? orderForm.requesterId,
    pickupLocationId: undefined,
    pickupAddress: '',
    deliveryLocationId: undefined,
    deliveryAddress: '',
    isUrgent: payload.type === 'EXPRESS' ? 1 : (payload.isUrgent ?? 0),
    tags: payload.tags || '',
  }
}

function replaceOrderForm(nextForm: OrderCreatePayload) {
  const mutableOrderForm = orderForm as unknown as Record<string, unknown>
  for (const key of Object.keys(mutableOrderForm)) {
    delete mutableOrderForm[key]
  }
  Object.assign(orderForm, nextForm)
}

function resetOrderForm() {
  replaceOrderForm(buildOrderFormFromPreset(orderPresets[0]))
  publishProofFiles.value = []
  ElMessage.success('表单已重置')
}

function applyPreset(preset: typeof orderPresets[number]) {
  replaceOrderForm(buildOrderFormFromPreset(preset))
  ElMessage.success(`已套用 ${preset.name} 模板`)
}

function openPublishWithPreset(type: string, fallbackIndex: number) {
  const preset = orderPresets.find((item) => item.type === type) || orderPresets[fallbackIndex] || orderPresets[0]
  applyPreset(preset)
  selectView('publish')
  publishInitialStep.value = 1
}

async function handleHomeQuickAction(actionKey: string) {
  if (!currentUser.value) return
  if (actionKey === 'publish_express') {
    openPublishWithPreset('EXPRESS', 2)
    return
  }
  if (actionKey === 'publish_fetch') {
    openPublishWithPreset('FETCH', 0)
    return
  }
  if (actionKey === 'publish_send') {
    openPublishWithPreset('SEND', 1)
    return
  }
  if (actionKey === 'publish_food') {
    openPublishWithPreset('FOOD', 3)
    return
  }
  if (actionKey === 'publish_shopping') {
    openPublishWithPreset('SHOPPING', 4)
    return
  }
  if (actionKey === 'publish_help') {
    openPublishWithPreset('HELP', 5)
    return
  }
  if (actionKey === 'goto_mine') {
    selectView('mine')
    return
  }
  if (actionKey === 'goto_wallet') {
    selectView('wallet')
    return
  }
  if (actionKey === 'goto_pool') {
    selectView('pool')
    return
  }
  if (actionKey === 'goto_admin') {
    selectView('admin')
    return
  }
  if (actionKey === 'refresh_data') {
    await loadData()
  }
}

async function doLogin(username = loginForm.username) {
  // 演示按钮传入 student/runner/runner2/admin 时，统一使用演示密码，方便快速切换角色。
  try {
    const isDemoUser = ['student', 'runner', 'runner2', 'admin'].includes(username)
    const password = isDemoUser ? '123456' : loginForm.password
    const data = await login({ username, password })
    setCurrentUser(data)
    loginForm.username = username
    orderForm.requesterId = data.id
    syncProfileForm(data)
    activeView.value = defaultView(data.role)
    ElMessage.success(`欢迎回来，${data.nickname}`)
    await loadData()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '登录失败')
  }
}

async function doRegister() {
  if (!registerForm.username || !registerForm.nickname || !registerForm.password) {
    ElMessage.warning('请填写用户名、昵称和密码')
    return
  }
  try {
    const data = await register(registerForm)
    setCurrentUser(data)
    orderForm.requesterId = data.id
    syncProfileForm(data)
    activeView.value = defaultView(data.role)
    ElMessage.success('注册成功，已自动登录')
    await loadData()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '注册失败')
  }
}

async function logout() {
  // 退出时清理 token、用户和所有业务缓存，避免换账号后看到上一角色的数据。
  setCurrentUser(null)
  activeView.value = 'home'
  orders.value = []
  walletRecords.value = []
  creditLogs.value = []
  disputes.value = []
  adminUsers.value = []
  announcements.value = []
  orderDisputeMap.value = {}
  dashboard.value = null
  notificationUnreadCount.value = 0
  notifications.value = []
  notificationTotal.value = 0
  notificationPage.value = 1
  runnerEligibility.value = null
  runnerOrderEligibilityMap.value = {}
  commonAddresses.value = []
  campusLocations.value = []
  orderAttachments.value = []
  publishProofFiles.value = []
  disputeProofFiles.value = []
  operationLogs.value = []
  operationLogLoading.value = false
  operationLogPage.value = 1
  operationLogTotal.value = 0
  orderTrendStats.value = []
  taskTypeStats.value = []
  orderStatusStats.value = []
  disputeStatusStats.value = []
  resetDialogs()
}

async function refreshProfile() {
  if (!currentUser.value) return
  const user = await fetchUser(currentUser.value.id)
  setCurrentUser(user)
  syncProfileForm(user)
}

async function loadPublishOptions() {
  if (currentUser.value?.role === 'STUDENT') {
    campusLocations.value = await fetchEnabledLocations()
    commonAddresses.value = await fetchCommonAddresses()
    return
  }
  commonAddresses.value = []
  campusLocations.value = currentUser.value?.role === 'ADMIN' ? [] : await fetchEnabledLocations()
}

async function loadData() {
  // 全局数据加载入口：登录后和关键操作后都会调用，保证各页面看到的是最新业务状态。
  if (!currentUser.value) return
  loading.value = true
  try {
    await loadPublishOptions()
    const data = await fetchOrders({ page: 1, size: 80 })
    orders.value = data.records
    await refreshProfile()
    if (hasCreditScore.value && currentUser.value) {
      walletRecords.value = await fetchWalletTransactions(currentUser.value.id)
      creditLogs.value = await fetchCreditScoreLogs(currentUser.value.id)
    } else {
      walletRecords.value = []
      creditLogs.value = []
    }
    notificationUnreadCount.value = (await fetchNotificationUnreadCount()).count
    await loadOrderDisputes()
    if (currentUser.value?.role === 'ADMIN') {
      announcements.value = await fetchAnnouncements()
    } else {
      announcements.value = []
    }
    if (currentUser.value?.role === 'RUNNER') {
      runnerEligibility.value = await fetchRunnerEligibility()
      await loadRunnerOrderEligibility()
    } else {
      runnerEligibility.value = null
      runnerOrderEligibilityMap.value = {}
    }
    if (currentUser.value?.role === 'ADMIN') {
      // 管理员额外加载后台统计图表、投诉、用户和审计日志；普通用户不访问管理员接口。
      dashboard.value = await fetchDashboard()
      disputes.value = await fetchDisputes()
      adminUsers.value = await fetchAdminUsers()
      const chartResults = await Promise.allSettled([
        fetchOrderTrend(7),
        fetchTaskTypeStats(),
        fetchOrderStatusStats(),
        fetchDisputeStatusStats(),
      ])
      orderTrendStats.value = chartResults[0].status === 'fulfilled' ? chartResults[0].value : []
      taskTypeStats.value = chartResults[1].status === 'fulfilled' ? chartResults[1].value : []
      orderStatusStats.value = chartResults[2].status === 'fulfilled' ? chartResults[2].value : []
      disputeStatusStats.value = chartResults[3].status === 'fulfilled' ? chartResults[3].value : []
      await loadOperationLogs()
    } else {
      orderTrendStats.value = []
      taskTypeStats.value = []
      orderStatusStats.value = []
      disputeStatusStats.value = []
    }
  } finally {
    loading.value = false
  }
  // 如果订单详情抽屉开着，同步刷新
  if (orderDetailDialog.visible && orderDetailDialog.order) {
    const orderId = orderDetailDialog.order.id
    try {
      const detail = await fetchOrderDetail(orderId)
      orderDetailDialog.order = detail
    } catch (_) {}
  }
}

async function loadOperationLogs() {
  if (currentUser.value?.role !== 'ADMIN') return
  operationLogLoading.value = true
  try {
    const data = await fetchOperationLogs({
      page: operationLogPage.value,
      size: operationLogSize.value,
      action: operationLogAction.value || undefined,
      operatorRole: operationLogRole.value || undefined,
      keyword: operationLogKeyword.value || undefined,
      startTime: operationLogStartTime.value || undefined,
      endTime: operationLogEndTime.value || undefined,
    })
    operationLogs.value = data.records
    operationLogTotal.value = data.total
  } finally {
    operationLogLoading.value = false
  }
}

async function loadOrderDisputes() {
  // 只为当前用户相关且处于投诉状态的订单补充投诉记录，用于订单状态文案区分“我投诉/被投诉”。
  const id = currentUser.value?.id
  const related = orders.value.filter((order) => id && (order.requesterId === id || order.runnerId === id) && ['DISPUTED', 'DISPUTE_RESOLVED'].includes(order.status))
  const entries = await Promise.all(related.map(async (order) => [order.id, await fetchOrderDisputes(order.id)] as const))
  orderDisputeMap.value = Object.fromEntries(entries)
}

async function loadRunnerOrderEligibility() {
  if (currentUser.value?.role !== 'RUNNER') {
    runnerOrderEligibilityMap.value = {}
    return
  }
  const pendingOrders = taskPool.value.slice(0, 80)
  if (!pendingOrders.length) {
    runnerOrderEligibilityMap.value = {}
    return
  }
  const runnerLocation = await getRunnerCurrentPosition(false)
  const results = await Promise.allSettled(
    pendingOrders.map(async (order) => [order.id, await fetchRunnerOrderEligibility(order.id, runnerLocation)] as const),
  )
  runnerOrderEligibilityMap.value = Object.fromEntries(
    results
      .filter((item): item is PromiseFulfilledResult<readonly [number, RunnerEligibility]> => item.status === 'fulfilled')
      .map((item) => item.value),
  )
}

async function getRunnerCurrentPosition(showWarning = true): Promise<RunnerPosition | undefined> {
  if (!navigator.geolocation) {
    if (showWarning) ElMessage.warning('当前浏览器不支持定位，无法判断接单距离')
    return undefined
  }
  return new Promise((resolve) => {
    navigator.geolocation.getCurrentPosition(
      (position) => resolve({
        latitude: position.coords.latitude,
        longitude: position.coords.longitude,
      }),
      () => {
        if (showWarning) ElMessage.warning('无法获取当前定位，请允许浏览器定位后再接单')
        resolve(undefined)
      },
      { enableHighAccuracy: true, timeout: 8000, maximumAge: 30000 },
    )
  })
}

async function loadNotifications() {
  if (!currentUser.value) return
  notificationLoading.value = true
  try {
    const pageData = await fetchNotifications(notificationPage.value, notificationSize.value)
    notifications.value = pageData.records
    notificationTotal.value = pageData.total
    notificationUnreadCount.value = (await fetchNotificationUnreadCount()).count
  } finally {
    notificationLoading.value = false
  }
}

async function markNotificationRead(item: NotificationItem) {
  await readNotification(item.id)
  await loadNotifications()
}

async function markAllNotificationsRead() {
  await readAllNotifications()
  ElMessage.success('全部消息已标记为已读')
  await loadNotifications()
}

async function openNotificationRelated(item: NotificationItem) {
  // 订单相关消息可以直接打开订单详情抽屉，减少用户从消息中心回找订单的成本。
  if (item.relatedType !== 'ORDER' || !item.relatedId) return
  const order = await fetchOrderDetail(item.relatedId)
  activeView.value = currentUser.value?.role === 'ADMIN' ? 'admin' : 'mine'
  await openOrderDetail(order)
}

async function confirmDialogOrCancel(title: string, message: string) {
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
}

async function acceptTask(order: ErrandOrder) {
  // 接单前先使用资格状态做友好提示；后端仍会进行强校验。
  if (!currentUser.value) return
  if (runnerEligibility.value && !runnerEligibility.value.eligible) {
    ElMessage.warning(runnerEligibility.value.reason || '当前不满足接单条件')
    return
  }
  const orderEligibility = runnerOrderEligibilityMap.value[order.id]
  if (orderEligibility && !orderEligibility.eligible) {
    ElMessage.warning(orderEligibility.reason || '该任务不满足顺路接单规则')
    return
  }
  // 从点击开始同步占用该订单，定位、确认弹窗和接口请求期间都不允许重复进入。
  await runAction(order.id, async () => {
    const runnerLocation = await getRunnerCurrentPosition(true)
    if (!runnerLocation) throw new OrderActionCancelledError()
    await confirmDialogOrCancel(
      '确认接单',
      isHelpLikeOrder(order) ? '确认接单后，请按学生诉求及时处理。' : '确认接单后，请及时完成取件和送达。',
    )
    return acceptOrder(order.id, currentUser.value!.id, runnerLocation)
  }, '接单成功')
}

function cancelRuleHint(order: ErrandOrder): string {
  if (!currentUser.value) return '请输入取消原因。'
  const isRunner = currentUser.value.id === order.runnerId
  if (isRunner && order.status === 'ACCEPTED') {
    return '取消接单将扣除信用分（-3），订单会回到待接单状态。'
  }
  if (order.status === 'PENDING') {
    return '待接单订单取消后将全额退还冻结金额。'
  }
  if (order.status === 'ACCEPTED') {
    return '已接单未取件，取消后将通知跑腿员并全额退款。'
  }
  if (order.status === 'PICKED_UP' || order.status === 'DELIVERED') {
    if (isHelpLikeOrder(order)) return '任务已开始或已完成，不能直接取消，请发起投诉处理。'
    return '跑腿员已取件/送达，不能直接取消，请发起投诉处理。'
  }
  return '请输入取消原因。'
}

async function requestCancelOrder(order: ErrandOrder) {
  // 取消必须填写原因，具体退款/扣分/禁止取消规则以后端返回为准。
  if (!currentUser.value) return
  if (order.status === 'PICKED_UP' || order.status === 'DELIVERED') {
    ElMessage.warning(isHelpLikeOrder(order) ? '任务已开始处理，请通过投诉处理' : '跑腿员已取件，请通过投诉处理')
    return
  }
  const operatorId = currentUser.value.id
  await runAction(order.id, async () => {
    let reason = ''
    try {
      const { value } = await ElMessageBox.prompt(cancelRuleHint(order), '取消订单', {
        inputType: 'textarea',
        inputPlaceholder: '请填写取消原因（必填）',
        inputValidator: (v) => (v && v.trim().length > 0 ? true : '取消原因不能为空'),
        confirmButtonText: '确认取消',
        cancelButtonText: '返回',
        type: 'warning',
      })
      reason = value.trim()
    } catch (error) {
      if (error === 'cancel' || error === 'close') throw new OrderActionCancelledError()
      throw error
    }
    return cancelOrder(order.id, operatorId, reason)
  }, '订单取消处理成功')
}

async function createAddress(payload: {
  name: string
  address: string
  contactName?: string
  contactPhone?: string
  remark?: string
  isDefault?: number
}) {
  await createCommonAddress(payload)
  ElMessage.success('常用地址已新增')
  await loadData()
}

async function updateAddress(id: number, payload: {
  name: string
  address: string
  contactName?: string
  contactPhone?: string
  remark?: string
  isDefault?: number
}) {
  await updateCommonAddress(id, payload)
  ElMessage.success('常用地址已更新')
  await loadData()
}

async function removeAddress(id: number) {
  try {
    await ElMessageBox.confirm('删除后不可恢复，确定删除该常用地址吗？', '删除地址', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消',
    })
    await deleteCommonAddress(id)
    ElMessage.success('常用地址已删除')
    await loadData()
  } catch {
    ElMessage.info('已取消删除')
  }
}

async function setAddressDefault(id: number) {
  await setDefaultCommonAddress(id)
  ElMessage.success('已设为默认地址')
  await loadData()
}

function applyCommonAddressToOrder(mode: 'pickup' | 'delivery', address: CommonAddress) {
  if (mode === 'pickup') {
    orderForm.pickupAddress = address.address
  } else {
    orderForm.deliveryAddress = address.address
  }
}

async function uploadProofs(orderId: number, type: OrderAttachment['type'], files: File[]) {
  // 多张凭证逐个上传，某一张失败会抛出错误并阻止后续业务误提示成功。
  if (!files.length) return
  for (const file of files) {
    await uploadOrderAttachment(orderId, type, file)
  }
}

const actionProofUploadRef = ref<any>(null)

function openActionProofDialog(mode: 'pickup' | 'deliver', order: ErrandOrder) {
  // 履约节点前弹出凭证上传窗口，便于留存服务证据。
  actionProofDialog.visible = true
  actionProofDialog.mode = mode
  actionProofDialog.order = order
  actionProofDialog.files = []
  // 清除上次残留的已选文件，确保取件和送达各自独立上传
  if (actionProofUploadRef.value) {
    actionProofUploadRef.value.clearFiles()
  }
}

async function submitActionProof() {
  // 先执行状态流转，再上传对应凭证；整个流程受订单守卫保护，成功或冲突后统一刷新。
  if (!currentUser.value || !actionProofDialog.order) return
  const order = actionProofDialog.order
  const mode = actionProofDialog.mode
  const isHelp = isHelpLikeOrder(order)
  const operatorId = currentUser.value.id
  const files = [...actionProofDialog.files]
  const successMessage = mode === 'pickup'
    ? (isHelp ? '已开始处理' : '已标记取件')
    : (isHelp ? '已标记完成' : '已标记送达')
  const outcome = await runAction(order.id, async () => {
    if (mode === 'pickup') {
      await pickupOrder(order.id, operatorId, isHelp ? '开始处理服务' : '已取到物品')
    } else {
      await deliverOrder(order.id, operatorId, isHelp ? '服务已完成' : '已送达目的地')
    }
    try {
      await uploadProofs(order.id, mode === 'pickup' ? 'PICKUP_PROOF' : 'DELIVERY_PROOF', files)
    } catch {
      ElMessage.warning('订单状态已更新，部分凭证未上传成功，请核对订单附件，勿重复提交状态变更')
    }
    return order
  }, successMessage)
  if ((outcome.status === 'success' || outcome.status === 'conflict')
      && actionProofDialog.order?.id === order.id && actionProofDialog.mode === mode) {
    actionProofDialog.visible = false
  }
}

async function openOrderDetail(order: ErrandOrder) {
  // 详情抽屉打开时按需加载详情、轨迹、投诉和附件，减少列表页初始请求量。
  orderDetailDialog.visible = true
  orderDetailDialog.loading = true
  orderDetailDialog.order = order
  orderAttachments.value = []
  try {
    const [logs, orderDisputes, attachments] = await Promise.all([
      fetchOrderLogs(order.id),
      fetchOrderDisputes(order.id),
      fetchOrderAttachments(order.id),
    ])
    orderDetailDialog.logs = logs
    orderDetailDialog.disputes = orderDisputes
    orderAttachments.value = attachments
  } finally {
    orderDetailDialog.loading = false
  }
}

async function refreshOpenOrderDetail() {
  if (!orderDetailDialog.order) return
  const orderId = orderDetailDialog.order.id
  orderDetailDialog.loading = true
  try {
    const [detail, logs, orderDisputes, attachments] = await Promise.all([
      fetchOrderDetail(orderId),
      fetchOrderLogs(orderId),
      fetchOrderDisputes(orderId),
      fetchOrderAttachments(orderId),
    ])
    orderDetailDialog.order = detail
    orderDetailDialog.logs = logs
    orderDetailDialog.disputes = orderDisputes
    orderAttachments.value = attachments
    await loadData()
  } finally {
    orderDetailDialog.loading = false
  }
}

async function refreshAfterOrderAction() {
  // 详情抽屉打开时刷新详情、轨迹、投诉和附件；否则只刷新列表及关联数据。
  if (orderDetailDialog.visible && orderDetailDialog.order) {
    await refreshOpenOrderDetail()
    return
  }
  await loadData()
}

async function sendOrderStatusNote(order: ErrandOrder, remark: string) {
  // 轻量沟通不做即时聊天，只把备注写入订单时间线并通知学生。
  try {
    await addOrderStatusNote(order.id, remark)
    ElMessage.success('状态备注已发送')
    if (orderDetailDialog.visible && orderDetailDialog.order?.id === order.id) {
      const [logs, orderDisputes] = await Promise.all([
        fetchOrderLogs(order.id),
        fetchOrderDisputes(order.id),
      ])
      orderDetailDialog.logs = logs
      orderDetailDialog.disputes = orderDisputes
    }
    await loadData()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '发送状态备注失败')
  }
}

async function openDisputeDetail(dispute: Dispute) {
  disputeDetailDialog.visible = true
  disputeDetailDialog.loading = true
  disputeDetailDialog.detail = null
  try {
    disputeDetailDialog.detail = await fetchDisputeDetail(dispute.id)
  } finally {
    disputeDetailDialog.loading = false
  }
}

async function submitOrder() {
  // 发布任务成功后再上传发布凭证，确保附件一定能关联到真实订单 id。
  if (!currentUser.value) return
  if (!canPublish.value) {
    ElMessage.warning('只有学生用户可以发布任务')
    return
  }
  try {
    if (!orderForm.title || !orderForm.pickupAddress || !orderForm.deliveryAddress) {
      ElMessage.warning(orderForm.type === 'HELP' ? '请填写任务标题和服务地址' : '请填写任务标题、取件地址和送达地点')
      return
    }
    if (!orderForm.fee || orderForm.fee <= 0) {
      ElMessage.warning('跑腿费用需要大于 0 元')
      return
    }
    if (!orderForm.estimatedMinutes || orderForm.estimatedMinutes <= 0) {
      ElMessage.warning('预计耗时需要大于 0 分钟')
      return
    }
    orderForm.requesterId = currentUser.value.id
    const created = await createOrder(orderForm)
    await uploadProofs(created.id, 'PUBLISH_PROOF', publishProofFiles.value)
    publishProofFiles.value = []
    ElMessage.success('任务已发布，费用已从钱包冻结')
    selectView('mine')
    await loadData()
    await scrollWorkspaceToTop()
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '发布失败')
  }
}

async function submitRating() {
  if (!currentUser.value || !ratingDialog.order) return
  const targetId = currentUser.value.id === ratingDialog.order.requesterId ? ratingDialog.order.runnerId : ratingDialog.order.requesterId
  if (!targetId) {
    ElMessage.warning('该订单没有可评价对象')
    return
  }
  await rateOrder(ratingDialog.order.id, {
    fromUserId: currentUser.value.id,
    toUserId: targetId,
    score: ratingDialog.score,
    content: ratingDialog.content,
  })
  ratingDialog.visible = false
  ElMessage.success('评价已提交')
  await loadData()
}

async function submitDispute() {
  // 投诉先创建投诉记录，再上传证据图片，管理员详情中会聚合展示这些附件。
  if (!currentUser.value || !disputeDialog.order) return
  if (!disputeDialog.reason.trim()) {
    ElMessage.warning('请填写投诉原因')
    return
  }
  await disputeOrder(disputeDialog.order.id, {
    initiatorId: currentUser.value.id,
    reason: disputeDialog.reason,
  })
  await uploadProofs(disputeDialog.order.id, 'DISPUTE_PROOF', disputeProofFiles.value)
  disputeProofFiles.value = []
  disputeDialog.visible = false
  ElMessage.success('投诉已提交，等待管理员处理')
  await loadData()
}

async function submitResolve() {
  // 管理员处理结果带结构化责任前缀，后端据此生成信用分变动和通知。
  if (!resolveDialog.dispute) return
  if (!resolveDialog.result.trim()) {
    ElMessage.warning('请填写处理结果')
    return
  }
  await resolveDispute(resolveDialog.dispute.id, resolveDialog.result.trim() || resolveDialog.responsibility)
  resolveDialog.visible = false
  disputeDetailDialog.visible = false
  ElMessage.success('投诉已处理')
  await loadData()
}

async function submitRecharge() {
  if (!currentUser.value) return
  if (!rechargeDialog.amount || rechargeDialog.amount <= 0) {
    ElMessage.warning('充值金额需要大于 0')
    return
  }
  await rechargeWallet(currentUser.value.id, rechargeDialog.amount)
  rechargeDialog.visible = false
  ElMessage.success('充值成功')
  await loadData()
}

async function submitWithdraw() {
  if (!currentUser.value) return
  if (currentUser.value.role !== 'RUNNER') {
    ElMessage.warning('只有跑腿员可以申请提现')
    return
  }
  if (!withdrawDialog.amount || withdrawDialog.amount <= 0) {
    ElMessage.warning('提现金额需要大于 0')
    return
  }
  if (withdrawDialog.amount > Number(currentUser.value.walletBalance || 0)) {
    ElMessage.warning('可提现余额不足')
    return
  }
  await withdrawWallet(currentUser.value.id, withdrawDialog.amount)
  withdrawDialog.visible = false
  ElMessage.success('提现申请已处理')
  await loadData()
}

async function submitAnnouncement() {
  if (!announcementDialog.title.trim() || !announcementDialog.content.trim()) {
    ElMessage.warning('请填写公告标题和内容')
    return
  }
  await createAnnouncement({
    title: announcementDialog.title,
    content: announcementDialog.content,
    visible: 1,
  })
  announcementDialog.visible = false
  announcementDialog.title = ''
  announcementDialog.content = ''
  ElMessage.success('公告已发布')
  await loadData()
}

async function submitProfile() {
  if (!currentUser.value) return
  if (!profileForm.nickname.trim()) {
    ElMessage.warning('昵称不能为空')
    return
  }
  await updateProfile(currentUser.value.id, profileForm)
  ElMessage.success('个人信息已更新')
  await loadData()
}

async function toggleUserStatus(user: LoginUser) {
  const nextStatus = user.status === 'DISABLED' ? 'ACTIVE' : 'DISABLED'
  if (nextStatus === 'DISABLED') {
    await ElMessageBox.confirm(`确认禁用用户「${user.nickname}」吗？禁用后该用户将无法正常使用平台。`, '禁用确认', {
      type: 'warning',
      confirmButtonText: '确认禁用',
      cancelButtonText: '取消',
    })
  }
  await updateUserStatus(user.id, nextStatus)
  ElMessage.success(nextStatus === 'ACTIVE' ? '用户已启用' : '用户已禁用')
  await loadData()
}

async function saveAdminUser(user: LoginUser) {
  if (!user.nickname?.trim()) {
    ElMessage.warning('用户昵称不能为空')
    return
  }
  const payload: Partial<LoginUser> = {
    nickname: user.nickname,
    phone: user.phone,
    studentNo: user.studentNo,
    role: user.role,
    status: user.status,
  }
  if (user.role !== 'ADMIN') {
    payload.walletBalance = Number(user.walletBalance || 0)
    payload.creditScore = Number(user.creditScore || 0)
  }
  if (user.role === 'STUDENT') {
    payload.frozenAmount = Number(user.frozenAmount || 0)
  }
  await updateAdminUser(user.id, payload)
  ElMessage.success('用户信息已更新')
  await loadData()
}
</script>

<template>
  <el-config-provider>
    <LoginView
      v-if="!currentUser"
      v-model:login-mode="loginMode"
      :login-form="loginForm"
      :register-form="registerForm"
      @login="doLogin"
      @register="doRegister"
    />

    <div v-else class="app-shell">
      <AppSidebar
        :active-view="activeView"
        :current-user="currentUser"
        :nav-items="navItems"
        :role-label="roleLabel"
        :has-credit-score="hasCreditScore"
        @select="selectView"
      />

      <main class="workspace">
        <AppTopbar
          :unread-count="notificationUnreadCount"
          @open-notifications="selectView('notifications')"
          @refresh="loadData"
          @logout="logout"
        />

        <HomeView
          v-if="activeView === 'home'"
          :current-user="currentUser"
          :summary-cards="summaryCards"
          :role-insights="roleInsights"
          :announcements="announcements"
          :todos="homeTodos"
          :quick-actions="homeQuickActions"
          @select-view="selectView"
          @quick-action="handleHomeQuickAction"
          @refresh-home="loadData"
        />

        <PublishOrderView
          v-if="activeView === 'publish' && currentUser.role === 'STUDENT'"
          :order-form="orderForm"
          :can-publish="canPublish"
          :current-user="currentUser"
          :common-addresses="commonAddresses"
          :campus-locations="campusLocations"
          :initial-step="publishInitialStep"
          @update-publish-proof-files="setPublishProofFiles"
          @apply-preset="applyPreset"
          @apply-common-address="applyCommonAddressToOrder"
          @save-common-address="createAddress"
          @reset="resetOrderForm"
          @submit="submitOrder"
          @recharge="rechargeDialog.visible = true"
        />

        <CommonAddressView
          v-if="activeView === 'addresses' && currentUser.role === 'STUDENT'"
          :addresses="commonAddresses"
          @create="createAddress"
          @update="updateAddress"
          @remove="removeAddress"
          @set-default="setAddressDefault"
        />

        <TaskPoolView
          v-if="activeView === 'pool' && currentUser.role === 'RUNNER'"
          v-model:order-keyword="orderKeyword"
          v-model:pool-type-filter="poolTypeFilter"
          v-model:pool-tag-filter="poolTagFilter"
          v-model:pool-urgent-only="poolUrgentOnly"
          v-model:pool-pickup-location-id="poolPickupLocationId"
          v-model:pool-delivery-location-id="poolDeliveryLocationId"
          v-model:pool-area-filter="poolAreaFilter"
          v-model:pool-location-type-filter="poolLocationTypeFilter"
          v-model:pool-sort="poolSort"
          :task-pool="taskPool"
          :loading="loading"
          :current-user="currentUser"
          :disputes-by-order="orderDisputeMap"
          :runner-eligibility="runnerEligibility"
          :runner-order-eligibility-map="runnerOrderEligibilityMap"
          :campus-locations="campusLocations"
          :pending-order-ids="pendingOrderIds"
          @reset-filters="resetPoolFilters"
          @view-detail="openOrderDetail"
          @accept="acceptTask"
        />

        <MyOrdersView
          v-if="activeView === 'mine'"
          v-model:order-keyword="orderKeyword"
          v-model:my-status-filter="myStatusFilter"
          :current-user="currentUser"
          :orders="filteredMyOrders"
          :loading="loading"
          :disputes-by-order="orderDisputeMap"
          :pending-order-ids="pendingOrderIds"
          @cancel="requestCancelOrder"
          @pickup="(order) => openActionProofDialog('pickup', order)"
          @deliver="(order) => openActionProofDialog('deliver', order)"
          @complete="(order) => confirmAction(order.id, '确认完成', completeConfirmContent(order), () => completeOrder(order.id, currentUser!.id), '订单完成，费用已结算')"
          @rate="openRating"
          @dispute="openDispute"
          @detail="openOrderDetail"
          @goto-primary="openPrimaryTaskView"
        />

        <WalletView
          v-if="activeView === 'wallet' && currentUser.role !== 'ADMIN'"
          :current-user="currentUser"
          :wallet-records="walletRecords"
          :credit-logs="creditLogs"
          @recharge="rechargeDialog.visible = true"
          @withdraw="withdrawDialog.visible = true"
        />

        <NotificationCenterView
          v-if="activeView === 'notifications'"
          v-model:page="notificationPage"
          v-model:size="notificationSize"
          :current-user="currentUser"
          :notifications="notifications"
          :total="notificationTotal"
          :loading="notificationLoading"
          @read="markNotificationRead"
          @read-all="markAllNotificationsRead"
          @open-related="openNotificationRelated"
          @update:page="loadNotifications"
          @update:size="loadNotifications"
        />

        <ProfileView
          v-if="activeView === 'profile' && currentUser.role !== 'ADMIN'"
          :current-user="currentUser"
          :role-label="roleLabel"
          :profile-form="profileForm"
          @submit="submitProfile"
        />

        <AdminDashboardView
          v-if="activeView === 'admin' && currentUser.role === 'ADMIN'"
          :orders="orders"
          v-model:admin-dispute-filter="adminDisputeFilter"
          v-model:admin-user-keyword="adminUserKeyword"
          v-model:dispute-detail-visible="disputeDetailDialog.visible"
          :dashboard="dashboard"
          :disputes="disputes"
          :announcements="announcements"
          :admin-users="adminUsers"
          :order-trend-stats="orderTrendStats"
          :task-type-stats="taskTypeStats"
          :order-status-stats="orderStatusStats"
          :dispute-status-stats="disputeStatusStats"
          :dispute-detail-loading="disputeDetailDialog.loading"
          :dispute-detail="disputeDetailDialog.detail"
          :operation-logs="operationLogs"
          :operation-log-loading="operationLogLoading"
          :operation-log-page="operationLogPage"
          :operation-log-size="operationLogSize"
          :operation-log-total="operationLogTotal"
          :operation-log-action="operationLogAction"
          :operation-log-role="operationLogRole"
          :operation-log-keyword="operationLogKeyword"
          :operation-log-start-time="operationLogStartTime"
          :operation-log-end-time="operationLogEndTime"
          @open-dispute-detail="openDisputeDetail"
          @open-resolve="openResolve"
          @open-order-detail="openOrderDetail"
          @open-announcement="announcementDialog.visible = true"
          @toggle-user-status="toggleUserStatus"
          @save-admin-user="saveAdminUser"
          @update:operation-log-page="(v) => { operationLogPage = v; loadOperationLogs() }"
          @update:operation-log-size="(v) => { operationLogSize = v; operationLogPage = 1; loadOperationLogs() }"
          @update:operation-log-action="(v) => { operationLogAction = v; operationLogPage = 1; loadOperationLogs() }"
          @update:operation-log-role="(v) => { operationLogRole = v; operationLogPage = 1; loadOperationLogs() }"
          @update:operation-log-keyword="(v) => { operationLogKeyword = v; operationLogPage = 1; loadOperationLogs() }"
          @update:operation-log-start-time="(v) => { operationLogStartTime = v; operationLogPage = 1; loadOperationLogs() }"
          @update:operation-log-end-time="(v) => { operationLogEndTime = v; operationLogPage = 1; loadOperationLogs() }"
          @search-operation-logs="loadOperationLogs"
        />
      </main>

      <RatingDialog
        v-model="ratingDialog.visible"
        v-model:score="ratingDialog.score"
        v-model:content="ratingDialog.content"
        @submit="submitRating"
      />
      <DisputeDialog
        v-model="disputeDialog.visible"
        v-model:reason="disputeDialog.reason"
        @update-proof-files="setDisputeProofFiles"
        @submit="submitDispute"
      />
      <ResolveDisputeDialog
        v-model="resolveDialog.visible"
        v-model:responsibility="resolveDialog.responsibility"
        v-model:result="resolveDialog.result"
        @submit="submitResolve"
      />
      <RechargeDialog
        v-model="rechargeDialog.visible"
        v-model:amount="rechargeDialog.amount"
        @submit="submitRecharge"
      />
      <WithdrawDialog
        v-model="withdrawDialog.visible"
        v-model:amount="withdrawDialog.amount"
        :balance="Number(currentUser?.walletBalance || 0)"
        @submit="submitWithdraw"
      />
      <AnnouncementDialog
        v-model="announcementDialog.visible"
        v-model:title="announcementDialog.title"
        v-model:content="announcementDialog.content"
        @submit="submitAnnouncement"
      />
      <OrderDetailDrawer
        v-model="orderDetailDialog.visible"
        :loading="orderDetailDialog.loading"
        :order="orderDetailDialog.order"
        :logs="orderDetailDialog.logs"
        :disputes="orderDetailDialog.disputes"
        :attachments="orderAttachments"
        :current-user="currentUser"
        :disputes-by-order="orderDisputeMap"
        :pending-order-ids="pendingOrderIds"
        @cancel="requestCancelOrder"
        @pickup="(order) => openActionProofDialog('pickup', order)"
        @deliver="(order) => openActionProofDialog('deliver', order)"
        @complete="(order) => confirmAction(order.id, '确认完成', completeConfirmContent(order), () => completeOrder(order.id, currentUser!.id), '订单完成，费用已结算')"
        @rate="openRating"
        @dispute="openDispute"
        @status-note="sendOrderStatusNote"
        @collaboration-changed="refreshOpenOrderDetail"
      />

      <el-dialog v-model="actionProofDialog.visible" :title="actionProofTitle()" width="520px">
        <el-alert :title="actionProofAlertTitle()" type="info" :closable="false" show-icon />
        <el-upload
          ref="actionProofUploadRef"
          style="margin-top: 12px;"
          action="#"
          :auto-upload="false"
          :limit="6"
          accept=".jpg,.jpeg,.png,.webp"
          list-type="picture-card"
          @change="onActionProofChange"
        >
          <span>上传图片</span>
        </el-upload>
        <template #footer>
          <el-button @click="actionProofDialog.visible = false">取消</el-button>
          <el-button type="primary" :disabled="actionProofPending" :loading="actionProofPending" @click="submitActionProof">确认提交</el-button>
        </template>
      </el-dialog>
    </div>
  </el-config-provider>
</template>
