<script setup lang="ts">
/**
 * 发布任务视图：把学生发布任务拆成“模板选择、信息填写、费用确认”三步。
 *
 * 前端在这里做友好校验和费用建议展示，后端仍会再次校验金额、截止时间
 * 等关键字段，避免用户绕过页面直接调用接口。
 */
import { Clock, Files, Location, Plus, Refresh, ShoppingBag, Van } from '@element-plus/icons-vue'
import { computed, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { UploadFile, UploadFiles } from 'element-plus'
import { fetchBicyclingRoute, fetchRewardSuggestion, type RewardSuggestion } from '../api'
import type { CampusLocation, CommonAddress, LoginUser, OrderCreatePayload } from '../api/types'
import AmapAddressPicker, { type AmapPickedAddress } from '../components/common/AmapAddressPicker.vue'
import PageHeader from '../components/common/PageHeader.vue'
import { useNearbyAddressSuggestions, type AddressSuggestion } from '../composables/useNearbyAddressSuggestions'
import { orderPresets, orderTagOptions, taskTypeOptions } from '../utils/constants'
import { formatMoney } from '../utils/format'
import {
  calculateRouteRewardEstimate,
  formatRouteDistance,
  type RouteRewardEstimate,
} from '../utils/routeRewardEstimate'

const props = defineProps<{
  orderForm: OrderCreatePayload
  canPublish: boolean
  currentUser: LoginUser
  commonAddresses: CommonAddress[]
  campusLocations: CampusLocation[]
  initialStep?: number
}>()

const emit = defineEmits<{
  applyPreset: [preset: typeof orderPresets[number]]
  reset: []
  submit: []
  recharge: []
  applyCommonAddress: [mode: 'pickup' | 'delivery', address: CommonAddress]
  saveCommonAddress: [payload: { name: string; address: string; remark?: string; isDefault?: number }]
  updatePublishProofFiles: [files: File[]]
}>()

const activeStep = ref(0)
const confirmVisible = ref(false)
const selectedTemplateName = ref('')
const shoppingMode = ref<'NEARBY' | 'SPECIFIED'>('NEARBY')
const shoppingStoreName = ref('')
const uploadResetKey = ref(0)
const dismissedCommonAddressKeys = ref(new Set<string>())
const nearbyPrepared = ref(false)
const pickupMapPickerVisible = ref(false)
const shoppingMapPickerVisible = ref(false)
const deliveryMapPickerVisible = ref(false)
type AddressOption = AddressSuggestion
interface RoutePoint {
  longitude: number
  latitude: number
  address: string
}

const templateMeta: Record<string, { subtitle: string; icon: typeof Files }> = {
  FETCH: { subtitle: '适合：快递站、快递柜、校门包裹', icon: Files },
  SEND: { subtitle: '适合：文件、物品、资料校内取送', icon: Van },
  EXPRESS: { subtitle: '适合：1对1急送，专属优先配送', icon: Clock },
  FOOD: { subtitle: '适合：食堂窗口、奶茶、小吃', icon: ShoppingBag },
  SHOPPING: { subtitle: '适合：日用百货、文具书籍、临时采购', icon: ShoppingBag },
  HELP: { subtitle: '适合：搬家、代排队、临时协助', icon: Plus },
}
const templateCards = computed(() => orderPresets.map((preset) => {
  const meta = templateMeta[preset.type] || { subtitle: '适合：其他校园跑腿任务', icon: Plus }
  return {
    name: preset.name,
    subtitle: meta.subtitle,
    icon: meta.icon,
    preset,
  }
}))
const currentTypePreset = computed(() => orderPresets.find((preset) => preset.type === props.orderForm.type))
const currentTaskTypeLabel = computed(() => taskTypeOptions.find((item) => item.value === props.orderForm.type)?.label || props.orderForm.type)
const isShoppingTask = computed(() => props.orderForm.type === 'SHOPPING')
const isHelpTask = computed(() => props.orderForm.type === 'HELP')
const isExpressTask = computed(() => props.orderForm.type === 'EXPRESS')

const hasDeadline = computed(() => Object.prototype.hasOwnProperty.call(props.orderForm, 'deadline'))
const feeAmount = computed(() => Number(props.orderForm.fee || 0))
const userBalance = computed(() => Number(props.currentUser.walletBalance || 0))
const balanceAfterFreeze = computed(() => userBalance.value - feeAmount.value)
const balanceEnough = computed(() => balanceAfterFreeze.value >= 0)
const rewardSuggestion = ref<RewardSuggestion | null>(null)
const suggesting = ref(false)
const pickupRoutePoint = ref<RoutePoint | null>(null)
const deliveryRoutePoint = ref<RoutePoint | null>(null)
const routeEstimating = ref(false)
const routeEstimateErrorText = ref('')
const routeDistanceMeters = ref(0)
const routeDurationMinutes = ref(0)
const routeRewardEstimate = ref<RouteRewardEstimate | null>(null)
let routeEstimateSeq = 0
const routeDistanceText = computed(() => formatRouteDistance(routeDistanceMeters.value))
const routeDurationText = computed(() => routeDurationMinutes.value > 0 ? `${Math.ceil(routeDurationMinutes.value)} 分钟` : '未获取')
const effectiveRewardSuggestion = computed<RewardSuggestion | null>(() => {
  if (!routeRewardEstimate.value) return rewardSuggestion.value
  return {
    suggestedReward: routeRewardEstimate.value.suggestedReward,
    baseReward: rewardSuggestion.value?.baseReward || 0,
    detailItems: [
      ...(rewardSuggestion.value?.detailItems || []),
      ...routeRewardEstimate.value.detailItems,
    ],
    message: '已结合高德骑行路线距离、导航预计耗时、任务标签和加急状态综合估算',
  }
})
const minutesMin = 5
const minutesMax = 240
const deadlineText = computed(() => (props.orderForm.deadline ? props.orderForm.deadline : '未设置'))
const taskInfoTip = computed(() => (
  isHelpTask.value
    ? '请写清楚要帮什么、在哪里服务、什么时候完成；搬家、代排队、送文件等都可以放在这里。'
    : '请补充本次任务的具体信息，地点和标题越清楚，接单越快。'
))
const itemDescPlaceholder = computed(() => (
  isHelpTask.value
    ? '例如：帮忙搬 2 个行李箱到东区宿舍；或帮我在校医院排队取号；请写清楚具体要做什么、时间和注意事项'
    : isShoppingTask.value
    ? '例如：晨光黑色中性笔 2 支、抽纸 1 提；请写清品牌/规格/数量和可接受替代品'
    : '例如：奶茶少冰、文件袋请勿折叠等'
))
const cancelRuleSummary = computed(() => [
  '待接单：可取消并全额退款',
  '已接单未取件：可取消并通知跑腿员',
  '已取件后：不能直接取消，请通过投诉处理',
])
const {
  locating,
  searchingNearby,
  nearbyErrorText,
  currentAddress,
  hasAmapKey,
  findAddressSuggestions,
  refreshNearbyAddresses,
} = useNearbyAddressSuggestions(
  computed(() => props.commonAddresses),
  computed(() => props.campusLocations),
)
const addressSuggestionStatus = computed(() => {
  if (locating.value) return '正在获取当前位置...'
  if (searchingNearby.value) return '正在搜索附近地图地点...'
  if (nearbyErrorText.value) return nearbyErrorText.value
  if (currentAddress.value) return `已定位到：${currentAddress.value.address}`
  return hasAmapKey.value
    ? '可使用高德定位，并按距离从近到远推荐附近地图地点'
    : '未配置地图 Key，无法获取地图地点；仍可手动输入'
})
const helpServiceAddress = computed({
  get: () => normalizeAddress(props.orderForm.deliveryAddress || props.orderForm.pickupAddress || ''),
  set: (value: string) => syncHelpServiceAddress(value),
})

function isCommonAddressForMode(address: CommonAddress, mode: 'pickup' | 'delivery') {
  const usageText = `${address.name || ''} ${address.remark || ''}`
  const markedPickup = usageText.includes('取件')
  const markedDelivery = usageText.includes('送达')
  if (markedPickup && !markedDelivery) return mode === 'pickup'
  if (markedDelivery && !markedPickup) return mode === 'delivery'
  return true
}

function normalizeAddress(address: string) {
  return address.trim().replace(/\s+/g, ' ')
}

function toRoutePoint(value?: { longitude?: number; latitude?: number; address?: string }): RoutePoint | null {
  const longitude = Number(value?.longitude)
  const latitude = Number(value?.latitude)
  if (!Number.isFinite(longitude) || !Number.isFinite(latitude)) return null
  return {
    longitude,
    latitude,
    address: normalizeAddress(value?.address || ''),
  }
}

function clearRouteEstimate(message = '') {
  routeDistanceMeters.value = 0
  routeDurationMinutes.value = 0
  routeRewardEstimate.value = null
  routeEstimateErrorText.value = message
}

async function planRidingRoute(pickup: RoutePoint, delivery: RoutePoint) {
  const route = await fetchBicyclingRoute({
    originLat: pickup.latitude,
    originLng: pickup.longitude,
    destinationLat: delivery.latitude,
    destinationLng: delivery.longitude,
  })
  const distanceMeters = Number(route?.distanceMeters || 0)
  const durationMinutes = Math.max(1, Math.ceil(Number(route?.durationSeconds || 0) / 60))
  return { distanceMeters, durationMinutes }
}

function refreshRouteRewardEstimate() {
  if (!routeDistanceMeters.value && !routeDurationMinutes.value) {
    routeRewardEstimate.value = null
    return
  }
  routeRewardEstimate.value = calculateRouteRewardEstimate({
    taskType: props.orderForm.type,
    tags: props.orderForm.tags,
    isUrgent: props.orderForm.isUrgent,
    routeDistanceMeters: routeDistanceMeters.value,
    routeDurationMinutes: routeDurationMinutes.value,
    backendSuggestedReward: rewardSuggestion.value?.suggestedReward,
    backendBaseReward: rewardSuggestion.value?.baseReward,
  })
  props.orderForm.estimatedMinutes = routeRewardEstimate.value.estimatedMinutes
  props.orderForm.suggestedReward = routeRewardEstimate.value.suggestedReward
}

async function estimateRouteFromSelectedPoints(silent = false) {
  if (!pickupRoutePoint.value || !deliveryRoutePoint.value) {
    clearRouteEstimate(pickupRoutePoint.value || deliveryRoutePoint.value ? '请继续选择另一端地址，系统会自动估算路线' : '')
    return
  }
  const seq = ++routeEstimateSeq
  routeEstimating.value = true
  routeEstimateErrorText.value = ''
  try {
    const result = await planRidingRoute(pickupRoutePoint.value, deliveryRoutePoint.value)
    if (seq !== routeEstimateSeq) return
    routeDistanceMeters.value = result.distanceMeters
    routeDurationMinutes.value = result.durationMinutes
    refreshRouteRewardEstimate()
    if (!silent) {
      ElMessage.success('已根据高德骑行路线更新预计耗时和建议报酬')
    }
  } catch (error) {
    if (seq !== routeEstimateSeq) return
    clearRouteEstimate(error instanceof Error ? error.message : '路线估算失败')
  } finally {
    if (seq === routeEstimateSeq) routeEstimating.value = false
  }
}

function isExistingCommonAddress(address: string, mode: 'pickup' | 'delivery') {
  const normalized = normalizeAddress(address)
  return props.commonAddresses.some((item) => isCommonAddressForMode(item, mode) && normalizeAddress(item.address) === normalized)
}

function isExactCampusLocation(address: string) {
  const normalized = normalizeAddress(address)
  return props.campusLocations.some((item) => normalizeAddress(item.name) === normalized)
}

function markAddressAsCustom(mode: 'pickup' | 'delivery', address: string) {
  const selectedLocationId = mode === 'pickup' ? props.orderForm.pickupLocationId : props.orderForm.deliveryLocationId
  const selectedLocation = props.campusLocations.find((item) => item.id === selectedLocationId)
  if (mode === 'pickup') {
    if (!selectedLocation || !address.startsWith(selectedLocation.name)) {
      props.orderForm.pickupLocationId = undefined
    }
    return
  }
  if (!selectedLocation || !address.startsWith(selectedLocation.name)) {
    props.orderForm.deliveryLocationId = undefined
  }
}

function queryPickupAddressSuggestions(query: string, callback: (items: AddressOption[]) => void) {
  void findAddressSuggestions('pickup', query).then(callback)
}

function queryDeliveryAddressSuggestions(query: string, callback: (items: AddressOption[]) => void) {
  void findAddressSuggestions('delivery', query).then(callback)
}

function queryServiceAddressSuggestions(query: string, callback: (items: AddressOption[]) => void) {
  void findAddressSuggestions('service', query).then(callback)
}

function queryShoppingStoreSuggestions(query: string, callback: (items: AddressOption[]) => void) {
  void findAddressSuggestions('pickup', query).then(callback)
}

function prepareNearbyAddressCandidates() {
  if (nearbyPrepared.value) return
  nearbyPrepared.value = true
  void refreshNearbyAddresses()
}

function refreshNearbyAddressCandidates() {
  nearbyPrepared.value = true
  void refreshNearbyAddresses(true)
}

function suggestionSourceLabel(source: AddressOption['source']) {
  const labels: Record<AddressOption['source'], string> = {
    CURRENT: '当前位置',
    NEARBY: '附近',
  }
  return labels[source]
}

function enforceExpressOrderRules() {
  if (!isExpressTask.value) return
  props.orderForm.isUrgent = 1
}

function syncShoppingFieldsToOrderForm() {
  if (!isShoppingTask.value) return
  const storeName = normalizeAddress(shoppingStoreName.value)
  if (shoppingMode.value === 'SPECIFIED') {
    props.orderForm.pickupAddress = storeName
  } else {
    props.orderForm.pickupLocationId = undefined
    props.orderForm.pickupAddress = '骑手就近购买'
    pickupRoutePoint.value = null
    clearRouteEstimate('就近购买模式下无法确定固定取件路线；指定店铺后可自动估算')
  }
  const tags = new Set((props.orderForm.tags || '').split(',').map((item) => item.trim()).filter(Boolean))
  tags.add('代买')
  tags.add(shoppingMode.value === 'SPECIFIED' ? '指定店铺' : '就近购买')
  props.orderForm.tags = Array.from(tags).join(',')
}

function syncHelpServiceAddress(value: string) {
  const address = normalizeAddress(value)
  props.orderForm.pickupLocationId = undefined
  props.orderForm.deliveryLocationId = undefined
  props.orderForm.pickupAddress = address
  props.orderForm.deliveryAddress = address
  pickupRoutePoint.value = null
  deliveryRoutePoint.value = null
  clearRouteEstimate(address ? '服务地址已手动填写，如需自动估算请使用地图选择地址' : '')
}

function validateShoppingFields() {
  if (!isShoppingTask.value) return true
  if (!props.orderForm.itemDesc?.trim()) {
    ElMessage.warning('请填写要购买的商品、数量、规格或可接受替代品')
    return false
  }
  if (shoppingMode.value === 'SPECIFIED' && !shoppingStoreName.value.trim()) {
    ElMessage.warning('请填写指定店铺名称')
    return false
  }
  syncShoppingFieldsToOrderForm()
  return true
}

function validateHelpFields() {
  if (!isHelpTask.value) return true
  const address = normalizeAddress(helpServiceAddress.value)
  if (!address) {
    ElMessage.warning('请填写服务地址')
    return false
  }
  if (!props.orderForm.itemDesc?.trim()) {
    ElMessage.warning('请填写详细诉求，例如搬家、代排队、送文件等具体要帮什么')
    return false
  }
  syncHelpServiceAddress(address)
  const tags = new Set((props.orderForm.tags || '').split(',').map((item) => item.trim()).filter(Boolean))
  tags.add('帮忙')
  props.orderForm.tags = Array.from(tags).join(',')
  return true
}

async function maybeOfferSaveCommonAddress(mode: 'pickup' | 'delivery', value: string) {
  const address = normalizeAddress(value)
  markAddressAsCustom(mode, address)
  if (!address || isExistingCommonAddress(address, mode) || isExactCampusLocation(address)) return
  const key = `${mode}:${address}`
  if (dismissedCommonAddressKeys.value.has(key)) return
  try {
    await ElMessageBox.confirm(
      `是否将「${address}」保存为常用${mode === 'pickup' ? '取件' : '送达'}地址？`,
      '保存常用地址',
      {
        type: 'info',
        confirmButtonText: '保存',
        cancelButtonText: '暂不保存',
      },
    )
    emit('saveCommonAddress', {
      name: mode === 'pickup' ? '取件地址' : '送达地址',
      address,
      remark: `发布任务时保存：${mode === 'pickup' ? '取件' : '送达'}`,
      isDefault: 0,
    })
  } catch {
    dismissedCommonAddressKeys.value = new Set(dismissedCommonAddressKeys.value).add(key)
  }
}

async function maybeOfferSaveServiceAddress(value: string) {
  const address = normalizeAddress(value)
  syncHelpServiceAddress(address)
  if (!address || props.commonAddresses.some((item) => normalizeAddress(item.address) === address) || isExactCampusLocation(address)) return
  const key = `service:${address}`
  if (dismissedCommonAddressKeys.value.has(key)) return
  try {
    await ElMessageBox.confirm(`是否将「${address}」保存为常用服务地址？`, '保存常用地址', {
      type: 'info',
      confirmButtonText: '保存',
      cancelButtonText: '暂不保存',
    })
    emit('saveCommonAddress', {
      name: '服务地址',
      address,
      remark: '发布任务时保存：服务',
      isDefault: 0,
    })
  } catch {
    dismissedCommonAddressKeys.value = new Set(dismissedCommonAddressKeys.value).add(key)
  }
}

watch(
  () => props.initialStep,
  (step) => {
    activeStep.value = step === 1 || step === 2 ? step : 0
  },
  { immediate: true },
)

/**
 * 套用任务模板。
 *
 * 模板只负责把常见任务的默认标题、类型、费用、预计耗时写入表单；
 * 学生仍可以在下一步继续调整，避免模板变成强约束。
 */
function applyPresetToForm(preset: typeof orderPresets[number]) {
  emit('applyPreset', preset)
  selectedTemplateName.value = preset.name
  pickupRoutePoint.value = null
  deliveryRoutePoint.value = null
  clearRouteEstimate('')
  if (preset.type === 'SHOPPING') {
    shoppingMode.value = 'NEARBY'
    shoppingStoreName.value = ''
  }
  if (preset.type === 'EXPRESS') enforceExpressOrderRules()
  activeStep.value = 1
}

function chooseTemplate(item: (typeof templateCards.value)[number]) {
  if (!item.preset) return
  applyPresetToForm(item.preset)
  activeStep.value = 1
}

function applyCurrentTypePreset() {
  if (!currentTypePreset.value) return
  applyPresetToForm(currentTypePreset.value)
}

function resetLocalPublishState() {
  activeStep.value = 0
  confirmVisible.value = false
  selectedTemplateName.value = ''
  shoppingMode.value = 'NEARBY'
  shoppingStoreName.value = ''
  dismissedCommonAddressKeys.value = new Set()
  rewardSuggestion.value = null
  suggesting.value = false
  pickupRoutePoint.value = null
  deliveryRoutePoint.value = null
  clearRouteEstimate('')
  uploadResetKey.value += 1
  emit('updatePublishProofFiles', [])
}

function resetPublishForm() {
  resetLocalPublishState()
  emit('reset')
}

/**
 * 分步骤表单的下一步控制。
 *
 * 第二步进入第三步前先校验最核心的地址和标题字段，
 * 让用户尽早发现漏填项，减少最后提交时一次性报错的挫败感。
 */
function goNext() {
  enforceExpressOrderRules()
  if (activeStep.value === 0) {
    activeStep.value = 1
    return
  }
  if (activeStep.value === 1) {
    if (!props.orderForm.title?.trim()) {
      ElMessage.warning('请填写任务标题')
      return
    }
    if (!validateShoppingFields()) return
    if (!validateHelpFields()) return
    if (!isShoppingTask.value && !isHelpTask.value && !props.orderForm.pickupAddress?.trim()) {
      ElMessage.warning('请填写取件地址')
      return
    }
    if (!isHelpTask.value && !props.orderForm.deliveryAddress?.trim()) {
      ElMessage.warning('请填写送达地点')
      return
    }
    activeStep.value = 2
    syncFeeWithSuggestedReward()
  }
}

function goPrev() {
  activeStep.value = Math.max(0, activeStep.value - 1)
}

/**
 * 提交前的前端友好校验。
 *
 * 这些判断用于提前给出清晰提示；真正的数据安全仍由后端接口兜底，
 * 因为用户可以绕过浏览器页面直接构造请求。
 */
function submitWithCheck() {
  if (!validateShoppingFields()) return
  if (!validateHelpFields()) return
  enforceExpressOrderRules()
  syncFeeWithSuggestedReward()
  if (!props.orderForm.fee || props.orderForm.fee <= 0) {
    ElMessage.warning('系统定价暂未生成，请先选择取件和送达地点')
    return
  }
  if (!props.orderForm.estimatedMinutes || props.orderForm.estimatedMinutes < minutesMin || props.orderForm.estimatedMinutes > minutesMax) {
    ElMessage.warning(`预计耗时需在 ${minutesMin} ~ ${minutesMax} 分钟之间`)
    return
  }
  if (props.orderForm.deadline) {
    const deadline = new Date(props.orderForm.deadline).getTime()
    if (Number.isFinite(deadline) && deadline <= Date.now()) {
      ElMessage.warning('截止时间不能早于当前时间')
      return
    }
  }
  if (!balanceEnough.value) {
    ElMessage.warning('钱包余额不足，建议先充值后再发布')
    return
  }
  confirmVisible.value = true
}

function doSubmit() {
  confirmVisible.value = false
  emit('submit')
}

/**
 * 从已保存地址下拉项中填充取件或送达地址。
 *
 * 学生选中后仍可继续编辑；若编辑成一个新地址，会询问是否保存为常用地址。
 */
function chooseAddressOption(mode: 'pickup' | 'delivery' | 'service', option: AddressOption) {
  if (!option) return
  if (mode === 'service') {
    syncHelpServiceAddress(option.address)
    const point = toRoutePoint(option)
    pickupRoutePoint.value = point
    deliveryRoutePoint.value = point
    props.orderForm.pickupLatitude = point?.latitude
    props.orderForm.pickupLongitude = point?.longitude
    props.orderForm.deliveryLatitude = point?.latitude
    props.orderForm.deliveryLongitude = point?.longitude
    void estimateRouteFromSelectedPoints(true)
    return
  }
  if (mode === 'pickup') {
    props.orderForm.pickupLocationId = undefined
    props.orderForm.pickupAddress = option.address
    pickupRoutePoint.value = toRoutePoint(option)
    props.orderForm.pickupLatitude = pickupRoutePoint.value?.latitude
    props.orderForm.pickupLongitude = pickupRoutePoint.value?.longitude
  } else {
    props.orderForm.deliveryLocationId = undefined
    props.orderForm.deliveryAddress = option.address
    deliveryRoutePoint.value = toRoutePoint(option)
    props.orderForm.deliveryLatitude = deliveryRoutePoint.value?.latitude
    props.orderForm.deliveryLongitude = deliveryRoutePoint.value?.longitude
  }
  void estimateRouteFromSelectedPoints(true)
}

function chooseShoppingStoreOption(option: AddressOption) {
  if (!option) return
  shoppingStoreName.value = option.address
  props.orderForm.pickupLocationId = undefined
  props.orderForm.pickupAddress = option.address
  pickupRoutePoint.value = toRoutePoint(option)
  props.orderForm.pickupLatitude = pickupRoutePoint.value?.latitude
  props.orderForm.pickupLongitude = pickupRoutePoint.value?.longitude
  void estimateRouteFromSelectedPoints(true)
}

function onShoppingStoreChange(value: string) {
  shoppingStoreName.value = value
  props.orderForm.pickupAddress = value
  props.orderForm.pickupLatitude = undefined
  props.orderForm.pickupLongitude = undefined
  markAddressAsCustom('pickup', value)
  pickupRoutePoint.value = null
  clearRouteEstimate('已改为手动取件地址，请使用地图选择后自动估算路线')
}

function applyPickedPickupAddress(value: AmapPickedAddress) {
  props.orderForm.pickupLocationId = undefined
  props.orderForm.pickupAddress = value.address
  props.orderForm.pickupLatitude = value.latitude
  props.orderForm.pickupLongitude = value.longitude
  pickupRoutePoint.value = toRoutePoint(value)
  void estimateRouteFromSelectedPoints()
}

function applyPickedShoppingPickupAddress(value: AmapPickedAddress) {
  shoppingStoreName.value = value.address
  props.orderForm.pickupLocationId = undefined
  props.orderForm.pickupAddress = value.address
  props.orderForm.pickupLatitude = value.latitude
  props.orderForm.pickupLongitude = value.longitude
  pickupRoutePoint.value = toRoutePoint(value)
  void estimateRouteFromSelectedPoints()
}

function applyPickedDeliveryAddress(value: AmapPickedAddress) {
  props.orderForm.deliveryLocationId = undefined
  props.orderForm.deliveryAddress = value.address
  props.orderForm.deliveryLatitude = value.latitude
  props.orderForm.deliveryLongitude = value.longitude
  deliveryRoutePoint.value = toRoutePoint(value)
  void estimateRouteFromSelectedPoints()
}

/**
 * 收集发布凭证图片。
 *
 * Element Plus Upload 维护的是 UploadFile 列表，真正上传接口需要原始 File，
 * 因此这里统一提取 raw 文件后交给父组件处理。
 */
function onPublishProofChange(_file: UploadFile, files: UploadFiles) {
  const rawFiles = files
    .map((item) => item.raw)
    .filter((item): item is NonNullable<typeof item> => Boolean(item))
    .map((item) => item as File)
  emit('updatePublishProofFiles', rawFiles)
}

function syncFeeWithSuggestedReward() {
  if (!effectiveRewardSuggestion.value) return
  const suggested = Number(effectiveRewardSuggestion.value.suggestedReward || 0)
  if (!Number.isFinite(suggested) || suggested <= 0) return
  props.orderForm.fee = suggested
  props.orderForm.suggestedReward = props.orderForm.fee
}

watch(
  () => props.orderForm.pickupAddress,
  (address) => {
    if (pickupRoutePoint.value && normalizeAddress(address || '') !== normalizeAddress(pickupRoutePoint.value.address)) {
      pickupRoutePoint.value = null
      clearRouteEstimate('取件地址已手动修改，请使用地图选择后自动估算路线')
    }
  },
)

watch(
  () => props.orderForm.deliveryAddress,
  (address) => {
    if (deliveryRoutePoint.value && normalizeAddress(address || '') !== normalizeAddress(deliveryRoutePoint.value.address)) {
      deliveryRoutePoint.value = null
      clearRouteEstimate('送达地点已手动修改，请使用地图选择后自动估算路线')
    }
  },
)

watch(
  () => [
    props.orderForm.type,
    props.orderForm.tags,
    props.orderForm.isUrgent,
    rewardSuggestion.value?.suggestedReward,
    rewardSuggestion.value?.baseReward,
    routeDistanceMeters.value,
    routeDurationMinutes.value,
  ],
  () => {
    enforceExpressOrderRules()
    refreshRouteRewardEstimate()
    if (activeStep.value === 2) syncFeeWithSuggestedReward()
  },
)

/**
 * 当影响费用的因素变化时自动刷新建议报酬。
 *
 * 建议金额作为发布时的冻结费用来源，进入确认步骤后由系统自动采用。
 */
watch(
  () => [
    props.orderForm.type,
    props.orderForm.estimatedMinutes,
    props.orderForm.isUrgent,
    props.orderForm.tags,
    props.orderForm.pickupLocationId,
    props.orderForm.deliveryLocationId,
  ],
  async () => {
    enforceExpressOrderRules()
    suggesting.value = true
    try {
      rewardSuggestion.value = await fetchRewardSuggestion({
        taskType: props.orderForm.type,
        estimatedMinutes: props.orderForm.estimatedMinutes,
        isUrgent: props.orderForm.isUrgent,
        tags: props.orderForm.tags,
        pickupLocationId: props.orderForm.pickupLocationId,
        deliveryLocationId: props.orderForm.deliveryLocationId,
        distanceMeters: routeDistanceMeters.value || undefined,
        durationSeconds: routeDurationMinutes.value > 0 ? Math.round(routeDurationMinutes.value * 60) : undefined,
      })
      props.orderForm.suggestedReward = Number(rewardSuggestion.value.suggestedReward || 0)
      if (activeStep.value === 2) syncFeeWithSuggestedReward()
    } catch (error) {
      rewardSuggestion.value = null
      ElMessage.warning((error as Error).message || '暂时无法获取费用建议，请稍后重试')
    } finally {
      suggesting.value = false
    }
  },
  { immediate: true },
)
</script>

<template>
  <section class="panel publish-wizard">
    <PageHeader title="发布跑腿任务" description="分三步完成发布，信息更清晰，也更不容易漏填。">
      <template #actions>
        <el-tag type="warning"><el-icon><Clock /></el-icon> 发布后费用将冻结</el-tag>
      </template>
    </PageHeader>
    <el-alert v-if="!canPublish" title="当前角色不是学生，只能查看任务，不能发布。" type="warning" :closable="false" />

    <div class="publish-workbench" :class="{ 'is-template-step': activeStep === 0 }">
      <aside class="publish-guide-column">
        <el-steps :active="activeStep" finish-status="success" direction="vertical" class="wizard-steps">
          <el-step title="选择模板" />
          <el-step title="填写任务信息" />
          <el-step title="确认费用和时间" />
        </el-steps>
        <div class="guide-template-list">
          <p class="wizard-tip">常用模板</p>
          <button
            v-for="item in templateCards"
            :key="`guide-${item.name}`"
            type="button"
            class="guide-template-button"
            :class="{ 'is-active': selectedTemplateName === item.name }"
            @click="chooseTemplate(item)"
          >
            <el-icon><component :is="item.icon" /></el-icon>
            <span>{{ item.name }}</span>
          </button>
        </div>
      </aside>

      <div class="publish-main-column">
        <div v-if="activeStep === 0" class="wizard-body template-wizard-body">
          <p class="wizard-tip">先选一个模板可自动填充常用信息，也可以直接下一步手动填写。</p>
          <div class="template-grid">
        <button
          v-for="item in templateCards"
          :key="item.name"
          type="button"
          class="template-card"
          :class="{ 'is-active': selectedTemplateName === item.name }"
          @click="chooseTemplate(item)"
        >
          <el-icon class="template-icon"><component :is="item.icon" /></el-icon>
          <strong>{{ item.name }}</strong>
          <span>{{ item.subtitle }}</span>
        </button>
      </div>
      <el-alert
        v-if="selectedTemplateName"
        class="template-alert"
        type="success"
        :closable="false"
        :title="`已套用 ${selectedTemplateName} 模板`"
      />
        </div>

        <div v-if="activeStep === 1" class="wizard-body">
      <p class="wizard-tip">{{ taskInfoTip }}</p>
      <el-form label-position="top" class="publish-form">
        <el-form-item label="任务标题"><el-input v-model="orderForm.title" maxlength="60" show-word-limit /></el-form-item>
        <el-form-item label="任务类型">
          <div class="type-template-row">
            <el-select v-model="orderForm.type" class="task-type-select">
              <el-option v-for="item in taskTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
            <div class="type-template-actions">
              <el-tag type="info" effect="plain">当前：{{ currentTaskTypeLabel }}</el-tag>
              <el-button v-if="currentTypePreset" type="primary" plain :icon="Files" :disabled="!canPublish" @click="applyCurrentTypePreset">
                套用该类型模板
              </el-button>
            </div>
          </div>
        </el-form-item>
        <template v-if="isShoppingTask">
          <el-form-item label="购买方式">
            <el-radio-group v-model="shoppingMode">
              <el-radio-button label="NEARBY">骑手就近购买</el-radio-button>
              <el-radio-button label="SPECIFIED">指定店铺购买</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item v-if="shoppingMode === 'SPECIFIED'" label="指定店铺 / 取件地址">
            <div class="address-picker-row">
              <el-autocomplete
                v-model="shoppingStoreName"
                class="address-autocomplete"
                :fetch-suggestions="queryShoppingStoreSuggestions"
                value-key="label"
                clearable
                :trigger-on-focus="true"
                placeholder="输入或选择店铺/取件地址，例如南门便利店、校内文具店、食堂窗口"
                @select="chooseShoppingStoreOption"
                @change="onShoppingStoreChange"
                @focus="prepareNearbyAddressCandidates"
              >
                <template #default="{ item }">
                  <div class="address-suggestion-option">
                    <div>
                      <strong>{{ item.label }}</strong>
                      <span>{{ item.subtitle || item.address }}</span>
                    </div>
                    <el-tag size="small" effect="plain">{{ suggestionSourceLabel(item.source) }}</el-tag>
                  </div>
                </template>
              </el-autocomplete>
              <el-button :icon="Location" plain @click="shoppingMapPickerVisible = true">地图选择</el-button>
            </div>
          </el-form-item>
        </template>
        <div class="nearby-address-toolbar">
          <div class="nearby-address-status">
            <el-icon><Location /></el-icon>
            <span>{{ addressSuggestionStatus }}</span>
          </div>
          <el-button
            size="small"
            plain
            :icon="Refresh"
            :loading="locating || searchingNearby"
            @click="refreshNearbyAddressCandidates"
          >
            刷新附近地址
          </el-button>
        </div>
        <el-form-item v-if="isHelpTask" label="服务地址">
          <el-autocomplete
            v-model="helpServiceAddress"
            class="address-autocomplete"
            :fetch-suggestions="queryServiceAddressSuggestions"
            value-key="label"
            clearable
            :trigger-on-focus="true"
            placeholder="输入服务地址，例如宿舍楼、教学楼、校医院、校门口"
            @select="chooseAddressOption('service', $event)"
            @change="maybeOfferSaveServiceAddress($event)"
            @focus="prepareNearbyAddressCandidates"
          >
            <template #default="{ item }">
              <div class="address-suggestion-option">
                <div>
                  <strong>{{ item.label }}</strong>
                  <span>{{ item.subtitle || item.address }}</span>
                </div>
                <el-tag size="small" effect="plain">{{ suggestionSourceLabel(item.source) }}</el-tag>
              </div>
            </template>
          </el-autocomplete>
        </el-form-item>
        <el-form-item v-if="!isShoppingTask && !isHelpTask" label="取件地址">
          <div class="address-picker-row">
            <el-autocomplete
              v-model="orderForm.pickupAddress"
              class="address-autocomplete"
              :fetch-suggestions="queryPickupAddressSuggestions"
              value-key="label"
              clearable
              :trigger-on-focus="true"
              placeholder="输入或选择取件地址"
              @select="chooseAddressOption('pickup', $event)"
              @change="maybeOfferSaveCommonAddress('pickup', $event)"
              @focus="prepareNearbyAddressCandidates"
            >
              <template #default="{ item }">
                <div class="address-suggestion-option">
                  <div>
                    <strong>{{ item.label }}</strong>
                    <span>{{ item.subtitle || item.address }}</span>
                  </div>
                  <el-tag size="small" effect="plain">{{ suggestionSourceLabel(item.source) }}</el-tag>
                </div>
              </template>
            </el-autocomplete>
            <el-button :icon="Location" plain @click="pickupMapPickerVisible = true">地图选择</el-button>
          </div>
        </el-form-item>
        <el-form-item v-if="!isHelpTask" label="送达地点">
          <div class="address-picker-row">
            <el-autocomplete
              v-model="orderForm.deliveryAddress"
              class="address-autocomplete"
              :fetch-suggestions="queryDeliveryAddressSuggestions"
              value-key="label"
              clearable
              :trigger-on-focus="true"
              placeholder="输入或选择送达地点"
              @select="chooseAddressOption('delivery', $event)"
              @change="maybeOfferSaveCommonAddress('delivery', $event)"
              @focus="prepareNearbyAddressCandidates"
            >
              <template #default="{ item }">
                <div class="address-suggestion-option">
                  <div>
                    <strong>{{ item.label }}</strong>
                    <span>{{ item.subtitle || item.address }}</span>
                  </div>
                  <el-tag size="small" effect="plain">{{ suggestionSourceLabel(item.source) }}</el-tag>
                </div>
              </template>
            </el-autocomplete>
            <el-button :icon="Location" plain @click="deliveryMapPickerVisible = true">地图选择</el-button>
          </div>
        </el-form-item>
        <el-form-item :label="isHelpTask ? '详细诉求' : '物品说明'"><el-input v-model="orderForm.itemDesc" type="textarea" :rows="3" :placeholder="itemDescPlaceholder" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="orderForm.remark" placeholder="如联系时间、是否贵重物品、是否需要排队等" /></el-form-item>
        <el-form-item label="发布凭证（可选）">
          <el-upload
            :key="uploadResetKey"
            action="#"
            :auto-upload="false"
            :limit="3"
            accept=".jpg,.jpeg,.png,.webp"
            list-type="picture-card"
            @change="onPublishProofChange"
          >
            <el-icon><Plus /></el-icon>
          </el-upload>
          <small class="muted">仅支持 jpg/jpeg/png/webp，单张不超过 5MB。</small>
        </el-form-item>
        <el-form-item label="任务标签">
          <el-select
            :model-value="orderForm.tags ? orderForm.tags.split(',').filter(Boolean) : []"
            multiple
            clearable
            collapse-tags
            collapse-tags-tooltip
            placeholder="可多选任务标签，帮助跑腿员快速判断"
            @update:model-value="orderForm.tags = Array.isArray($event) ? $event.join(',') : ''"
          >
            <el-option v-for="tag in orderTagOptions" :key="tag" :label="tag" :value="tag" />
          </el-select>
        </el-form-item>
        <el-form-item label="是否加急">
          <el-switch v-model="orderForm.isUrgent" :active-value="1" :inactive-value="0" active-text="加急任务" inactive-text="普通任务" />
        </el-form-item>
      </el-form>
        </div>

        <div v-if="activeStep === 2" class="wizard-body">
      <p class="wizard-tip">最后确认系统自动计算的费用和时效，提交后按该金额冻结本次跑腿费用。</p>
      <el-form label-position="top" class="publish-form">
        <el-form-item label="跑腿费用">
          <div class="freeze-card" style="width: 100%; margin-top: 0;">
            <div class="freeze-row">
              <span>系统自动定价</span>
              <strong>{{ formatMoney(feeAmount) }}</strong>
            </div>
            <div class="freeze-row total">
              <span>费用来源</span>
              <strong>按任务类型、路线、耗时、加急和标签自动计算</strong>
            </div>
          </div>
        </el-form-item>
        <el-form-item label="预计耗时">
          <div class="freeze-card" style="width: 100%; margin-top: 0;">
            <div class="freeze-row">
              <span>系统自动预计</span>
              <strong>{{ orderForm.estimatedMinutes || '-' }} 分钟</strong>
            </div>
            <div class="freeze-row total">
              <span>耗时来源</span>
              <strong>按地图骑行路线、任务类型和处理预留自动生成</strong>
            </div>
          </div>
          <small class="muted">
            使用地图选择取件和送达地点后，系统会自动更新预计耗时，无需手动输入。
          </small>
        </el-form-item>
        <el-form-item v-if="hasDeadline" label="截止时间">
          <el-date-picker
            v-model="orderForm.deadline"
            type="datetime"
            format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="可选：设置期望完成时间"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <h3 class="analysis-title">系统预测与分析</h3>
      <div class="analysis-panel">
        <div class="analysis-section" v-loading="routeEstimating">
          <h4>路线与耗时估算</h4>
          <div class="analysis-metrics">
            <div class="analysis-metric"><span>路线距离</span><strong>{{ routeDistanceText }}</strong></div>
            <div class="analysis-metric"><span>导航预计</span><strong>{{ routeDurationText }}</strong></div>
            <div class="analysis-metric"><span>系统耗时</span><strong>{{ orderForm.estimatedMinutes || '-' }} 分钟</strong></div>
          </div>

        </div>
        <div class="analysis-section" v-loading="suggesting || routeEstimating">
          <h4>系统定价</h4>
          <div class="analysis-metrics">
            <div class="analysis-metric"><span>本次定价</span><strong>{{ formatMoney(effectiveRewardSuggestion?.suggestedReward || 0) }}</strong></div>
            <div class="analysis-metric"><span>系统基准</span><strong>{{ formatMoney(effectiveRewardSuggestion?.baseReward || 0) }}</strong></div>
            <div class="analysis-metric" v-for="(item, idx) in (effectiveRewardSuggestion?.detailItems || [])" :key="idx"><span>{{ item }}</span><strong /></div>
            <div class="analysis-metric"><span>说明</span><strong>{{ effectiveRewardSuggestion?.message || '-' }}</strong></div>
          </div>
          <el-alert type="success" :closable="false" title="系统定价将作为本次冻结费用，不支持手动修改。" show-icon style="margin-top: 8px" />
        </div>
        <div class="analysis-section">
          <h4>费用冻结确认</h4>
          <div class="analysis-metrics">
            <div class="analysis-metric"><span>当前钱包余额</span><strong>{{ formatMoney(userBalance) }}</strong></div>
            <div class="analysis-metric"><span>本次跑腿费用</span><strong class="is-cost">- {{ formatMoney(feeAmount) }}</strong></div>
            <div class="analysis-metric"><span>发布后冻结金额</span><strong>{{ formatMoney(feeAmount) }}</strong></div>
            <div class="analysis-metric"><span>冻结后预计可用余额</span><strong :class="{ 'is-low': !balanceEnough }">{{ formatMoney(balanceAfterFreeze) }}</strong></div>
          </div>
          <el-alert v-if="!balanceEnough" type="warning" :closable="false" title="余额不足，建议先充值后再发布。" show-icon />
        </div>
        <div class="analysis-section">
          <h4>取消规则</h4>
          <ul class="analysis-rules">
            <li v-for="item in cancelRuleSummary" :key="item">{{ item }}</li>
          </ul>
        </div>
      </div>
        </div>
      </div>

    <div class="wizard-actions">
      <el-button v-if="activeStep > 0" @click="goPrev">上一步</el-button>
      <el-button v-if="activeStep < 2" type="primary" :disabled="!canPublish" @click="goNext">下一步</el-button>
      <el-button v-if="activeStep === 2" type="primary" :icon="Plus" :disabled="!canPublish || !balanceEnough" @click="submitWithCheck">
        确认发布并冻结费用
      </el-button>
      <el-button v-if="activeStep === 2 && !balanceEnough" plain @click="emit('recharge')">去充值</el-button>
      <el-button plain @click="resetPublishForm">重置</el-button>
        </div>
    </div>

    <el-dialog v-model="confirmVisible" title="发布前确认" width="560px" destroy-on-close>
      <div class="freeze-card">
        <h4>费用冻结</h4>
        <div class="freeze-row"><span>当前余额</span><strong>{{ formatMoney(userBalance) }}</strong></div>
        <div class="freeze-row"><span>本次冻结</span><strong class="is-cost">- {{ formatMoney(feeAmount) }}</strong></div>
        <div class="freeze-row total"><span>冻结后可用余额</span><strong>{{ formatMoney(balanceAfterFreeze) }}</strong></div>
      </div>
      <div class="freeze-card">
        <h4>可见信息</h4>
        <div class="freeze-row"><span>大厅可见</span><strong>标题、地点、报酬、预计耗时</strong></div>
        <div class="freeze-row"><span>截止时间</span><strong>{{ deadlineText }}</strong></div>
      </div>
      <div class="freeze-card">
        <h4>取消规则</h4>
        <ul class="summary-list">
          <li v-for="item in cancelRuleSummary" :key="item">{{ item }}</li>
        </ul>
      </div>
      <template #footer>
        <el-button @click="confirmVisible = false">返回修改</el-button>
        <el-button type="primary" @click="doSubmit">确认发布并冻结费用</el-button>
      </template>
    </el-dialog>

    <AmapAddressPicker
      v-model="pickupMapPickerVisible"
      title="地图选择取件地址"
      :initial-keyword="orderForm.pickupAddress"
      @select="applyPickedPickupAddress"
    />
    <AmapAddressPicker
      v-model="shoppingMapPickerVisible"
      title="地图选择指定店铺 / 取件地址"
      :initial-keyword="shoppingStoreName"
      @select="applyPickedShoppingPickupAddress"
    />
    <AmapAddressPicker
      v-model="deliveryMapPickerVisible"
      title="地图选择送达地点"
      :initial-keyword="orderForm.deliveryAddress"
      @select="applyPickedDeliveryAddress"
    />
  </section>
</template>

<style scoped>
.type-template-row {
  display: grid;
  grid-template-columns: 1fr;
  gap: 8px;
}

.type-template-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.task-type-select,
.address-autocomplete {
  width: 100%;
}

.address-picker-row {
  min-width: 0;
  width: 100%;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
  align-items: center;
}

.nearby-address-toolbar {
  grid-column: 1 / -1;
  border: 1px solid #d9e7e1;
  border-radius: 8px;
  background: #f7fbf9;
  padding: 10px 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.nearby-address-status {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
  color: #486358;
  font-size: 13px;
  line-height: 1.45;
}

.nearby-address-status span {
  min-width: 0;
  overflow-wrap: anywhere;
}

.address-suggestion-option {
  min-width: 0;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  padding: 4px 0;
}

.address-suggestion-option strong,
.address-suggestion-option span {
  display: block;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.address-suggestion-option strong {
  color: #1f2e27;
  font-size: 14px;
}

.address-suggestion-option span {
  color: #6b7f76;
  font-size: 12px;
}

.route-estimate-card :deep(.el-alert) {
  margin: 8px 0;
}

@media (max-width: 640px) {
  .type-template-actions .el-button {
    width: 100%;
  }

  .nearby-address-toolbar {
    align-items: stretch;
    flex-direction: column;
  }

  .address-picker-row {
    grid-template-columns: 1fr;
  }
}


.publish-form .el-input-number { width: 100%; }
.analysis-title { font-size: 16px; font-weight: 700; color: #1f2e27; margin: 20px 0 10px 0; }
.analysis-panel { margin-top: 20px; padding-top: 16px; border-top: 2px solid #3da36f; display: grid; gap: 12px; }
.analysis-section { border: 1px solid #d7e4de; border-radius: 10px; background: #f9fcfa; padding: 16px; }
.analysis-section h4 { margin: 0 0 10px 0; font-size: 14px; font-weight: 700; color: #1f2e27; padding-bottom: 8px; border-bottom: 1px solid #e5e7eb; }
.analysis-metrics { display: grid; grid-template-columns: 1fr; gap: 6px; }
.analysis-metric { display: flex; justify-content: space-between; align-items: center; font-size: 14px; padding: 4px 0; }
.analysis-metric span { color: #5d7269; }
.analysis-metric strong { color: #203129; }
.is-cost { color: #e74c3c; }
.is-low { color: #e67e22; }
</style>
