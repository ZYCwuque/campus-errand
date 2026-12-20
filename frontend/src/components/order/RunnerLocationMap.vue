<script setup lang="ts">
import { Aim, Close, Location, Refresh, VideoPlay } from '@element-plus/icons-vue'
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { fetchRunnerLocation, reportRunnerLocation } from '../../api'
import type { ErrandOrder, LoginUser, RunnerLocation } from '../../api/types'
import { formatDate } from '../../utils/format'

declare global {
  interface Window {
    AMap?: any
    _AMapSecurityConfig?: {
      securityJsCode?: string
    }
    __campusErrandAmapLoader?: Promise<void>
  }
}

interface MapPoint {
  longitude: number
  latitude: number
  name: string
  address: string
}

const props = defineProps<{
  order: ErrandOrder
  currentUser: LoginUser
  active: boolean
  externalNavTarget?: { address: string; latitude?: number; longitude?: number } | null
}>()

const emit = defineEmits<{
  'update:externalNavTarget': [value: null]
}>()

const amapKey = String(import.meta.env.VITE_AMAP_KEY || '').trim()
const amapSecurityCode = String(import.meta.env.VITE_AMAP_SECURITY_CODE || '').trim()
const amapCity = String(import.meta.env.VITE_AMAP_CITY || '').trim()
const defaultMapLongitude = Number(import.meta.env.VITE_AMAP_DEFAULT_LNG || 116.397428)
const defaultMapLatitude = Number(import.meta.env.VITE_AMAP_DEFAULT_LAT || 39.90923)
const amapCallbackTimeoutMs = 6000
const mapEl = ref<HTMLDivElement | null>(null)
const location = ref<RunnerLocation | null>(null)
const pickupPoint = ref<MapPoint | null>(null)
const deliveryPoint = ref<MapPoint | null>(null)
const routePanelEl = ref<HTMLDivElement | null>(null)
const loading = ref(false)
const geocoding = ref(false)
const navigating = ref(false)
const reporting = ref(false)
const sharing = ref(false)
const errorText = ref('')
const geocodeErrorText = ref('')
const routeErrorText = ref('')
const routeSummary = ref('')
const routePanelVisible = ref(false)
const mapReady = ref(false)
let pollTimer: number | undefined
let shareTimer: number | undefined
let mapInstance: any = null
let ridingInstance: any = null
let mapMarkers: any[] = []

const activeStatuses = ['ACCEPTED', 'PICKED_UP', 'DELIVERED', 'DISPUTED', 'DISPUTE_RESOLVED']
const isActiveOrder = computed(() => activeStatuses.includes(props.order.status))
const isAssignedRunner = computed(() => props.order.runnerId === props.currentUser.id && props.currentUser.role === 'RUNNER')
const isRequester = computed(() => props.order.requesterId === props.currentUser.id && props.currentUser.role === 'STUDENT')
const isAdmin = computed(() => props.currentUser.role === 'ADMIN')
const canTrackRunner = computed(() => Boolean((isRequester.value || isAdmin.value) && props.order.runnerId))
const canFetchSharedLocation = computed(() => canTrackRunner.value && (isActiveOrder.value || isAdmin.value))
const canShowLocation = computed(() => props.currentUser.role === 'RUNNER' || canTrackRunner.value)
const canNavigateInPage = computed(() => props.currentUser.role === 'RUNNER')
const isPreviewNavigation = computed(() => canNavigateInPage.value && !isAssignedRunner.value)
const hasAmapKey = computed(() => Boolean(amapKey))
const pickupAddressText = computed(() => props.order.pickupLocationName || props.order.pickupAddress)
const deliveryAddressText = computed(() => props.order.deliveryLocationName || props.order.deliveryAddress)
const lastReportText = computed(() => location.value?.lastReportTime ? formatDate(location.value.lastReportTime) : '暂无')
const locationSummary = computed(() => {
  if (!location.value) return '暂无跑腿员位置'
  return `${Number(location.value.latitude).toFixed(6)}, ${Number(location.value.longitude).toFixed(6)}`
})
const emptyLocationText = computed(() => {
  if (isPreviewNavigation.value) return '点击“定位当前位置”后可在任务大厅预览导航路线'
  if (canTrackRunner.value) return isActiveOrder.value ? '跑腿员接单后尚未共享位置，请稍后刷新查看' : '当前任务暂无实时共享位置'
  return '暂无跑腿员上报位置'
})
const runnerPoint = computed<MapPoint | null>(() => {
  if (!location.value) return null
  return {
    longitude: Number(location.value.longitude),
    latitude: Number(location.value.latitude),
    name: '跑腿员当前位置',
    address: locationSummary.value,
  }
})

function formatRouteDistance(distance?: number) {
  if (!Number.isFinite(distance)) return '-'
  if (Number(distance) >= 1000) return `${(Number(distance) / 1000).toFixed(1)} 公里`
  return `${Math.round(Number(distance))} 米`
}

function formatRouteDuration(seconds?: number) {
  if (!Number.isFinite(seconds)) return '-'
  const minutes = Math.max(1, Math.round(Number(seconds) / 60))
  if (minutes >= 60) return `${Math.floor(minutes / 60)} 小时 ${minutes % 60} 分钟`
  return `${minutes} 分钟`
}

function clearTimers() {
  if (pollTimer) window.clearInterval(pollTimer)
  if (shareTimer) window.clearInterval(shareTimer)
  pollTimer = undefined
  shareTimer = undefined
}

function getLngLat(point: any) {
  const longitude = Number(typeof point?.getLng === 'function' ? point.getLng() : point?.lng)
  const latitude = Number(typeof point?.getLat === 'function' ? point.getLat() : point?.lat)
  if (!Number.isFinite(longitude) || !Number.isFinite(latitude)) return undefined
  return { longitude, latitude }
}

function loadAmapScript() {
  if (!hasAmapKey.value) return Promise.reject(new Error('未配置 VITE_AMAP_KEY'))
  if (window.AMap) return Promise.resolve()
  if (window.__campusErrandAmapLoader) return window.__campusErrandAmapLoader
  if (amapSecurityCode) {
    window._AMapSecurityConfig = {
      securityJsCode: amapSecurityCode,
    }
  }
  window.__campusErrandAmapLoader = new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = `https://webapi.amap.com/maps?v=2.0&key=${encodeURIComponent(amapKey)}`
    script.async = true
    script.onload = () => resolve()
    script.onerror = () => reject(new Error('地图脚本加载失败'))
    document.head.appendChild(script)
  })
  return window.__campusErrandAmapLoader
}

async function ensureAmapPlugins(plugins: string[]) {
  await loadAmapScript()
  await new Promise<void>((resolve, reject) => {
    let settled = false
    const timer = window.setTimeout(() => {
      if (settled) return
      settled = true
      reject(new Error(`高德插件加载超时：${plugins.join(', ')}`))
    }, amapCallbackTimeoutMs)
    window.AMap.plugin(plugins, () => {
      if (settled) return
      settled = true
      window.clearTimeout(timer)
      resolve()
    })
  })
}

function buildOrderPointFromCoordinates(
  longitude: number | undefined,
  latitude: number | undefined,
  name: string,
  address: string,
) {
  const normalizedLongitude = Number(longitude)
  const normalizedLatitude = Number(latitude)
  if (!Number.isFinite(normalizedLongitude) || !Number.isFinite(normalizedLatitude)) return null
  return {
    longitude: normalizedLongitude,
    latitude: normalizedLatitude,
    name,
    address,
  }
}

function geocodeAddress(address: string, name: string): Promise<MapPoint | null> {
  const keyword = address.trim()
  if (!keyword) return Promise.resolve(null)
  return new Promise((resolve, reject) => {
    let settled = false
    const finish = (point: MapPoint | null, error?: Error) => {
      if (settled) return
      settled = true
      window.clearTimeout(timer)
      if (error) {
        reject(error)
        return
      }
      resolve(point)
    }
    const timer = window.setTimeout(() => {
      finish(null, new Error('AMap.Geocoder 超时，请稍后重试'))
    }, amapCallbackTimeoutMs)
    const geocoder = new window.AMap.Geocoder({
      city: amapCity || undefined,
      extensions: 'base',
    })
    geocoder.getLocation(keyword, (status: string, result: any) => {
      const first = Array.isArray(result?.geocodes) ? result.geocodes[0] : undefined
      const point = getLngLat(first?.location)
      if (status !== 'complete' || !point) {
        finish(null)
        return
      }
      finish({
        ...point,
        name,
        address: first.formattedAddress || keyword,
      })
    })
  })
}

async function geocodeOrderAddresses() {
  if (!hasAmapKey.value) return
  const pickupByCoordinates = buildOrderPointFromCoordinates(
    props.order.pickupLongitude,
    props.order.pickupLatitude,
    '取件点',
    pickupAddressText.value,
  )
  const deliveryByCoordinates = buildOrderPointFromCoordinates(
    props.order.deliveryLongitude,
    props.order.deliveryLatitude,
    '送达点',
    deliveryAddressText.value,
  )
  pickupPoint.value = pickupByCoordinates
  deliveryPoint.value = deliveryByCoordinates
  if (pickupByCoordinates && deliveryByCoordinates) {
    geocodeErrorText.value = ''
    return
  }
  geocoding.value = true
  geocodeErrorText.value = ''
  try {
    await ensureAmapPlugins(['AMap.Geocoder'])
    const [pickupResult, deliveryResult] = await Promise.allSettled([
      pickupByCoordinates || geocodeAddress(pickupAddressText.value, '取件点'),
      deliveryByCoordinates || geocodeAddress(deliveryAddressText.value, '送达点'),
    ])
    const pickup = pickupResult.status === 'fulfilled' ? pickupResult.value : null
    const delivery = deliveryResult.status === 'fulfilled' ? deliveryResult.value : null
    pickupPoint.value = pickup
    deliveryPoint.value = delivery
    const geocodeError = [pickupResult, deliveryResult]
      .find((item): item is PromiseRejectedResult => item.status === 'rejected')
    if (geocodeError) {
      geocodeErrorText.value = geocodeError.reason instanceof Error ? geocodeError.reason.message : '订单地址解析失败'
    } else if (!pickup || !delivery) {
      geocodeErrorText.value = '部分订单地址未能被高德解析为坐标，可检查地址是否足够详细；如果订单保存了经纬度会优先使用经纬度。'
    }
  } catch (error) {
    geocodeErrorText.value = error instanceof Error ? error.message : '订单地址解析失败'
  } finally {
    geocoding.value = false
  }
}

function shouldResolveOrderPoints(silent: boolean) {
  if (!silent) return true
  return !pickupPoint.value || !deliveryPoint.value
}

function createMarkerContent(shortLabel: string, color: string) {
  const bgColorMap: Record<string, string> = {
    red: '#e74c3c',
    blue: '#3498db',
    green: '#27ae60',
  }
  const bgColor = bgColorMap[color] || '#666'
  return `<div style="
    width:36px;height:36px;
    background:${bgColor};
    border:2px solid #fff;
    border-radius:50%;
    box-shadow:0 2px 8px rgba(0,0,0,0.35);
    display:flex;align-items:center;justify-content:center;
    position:relative;
  ">
    <span style="
      color:#fff;
      font-size:15px;
      font-weight:700;
      line-height:1;
      white-space:nowrap;
      text-shadow:0 1px 2px rgba(0,0,0,0.2);
    ">${shortLabel}</span>
    <div style="
      position:absolute;bottom:-8px;left:50%;
      margin-left:-5px;
      width:0;height:0;
      border-left:5px solid transparent;
      border-right:5px solid transparent;
      border-top:8px solid ${bgColor};
    "></div>
  </div>`
}

function createMarker(point: MapPoint, shortLabel: string, color: string) {
  const content = createMarkerContent(shortLabel, color)
  const marker = new window.AMap.Marker({
    position: [point.longitude, point.latitude],
    title: `${shortLabel}：${point.address}`,
    content,
    anchor: 'bottom-center',
  })
  return marker
}

function clearMapMarkers() {
  if (!mapInstance || !mapMarkers.length) return
  mapInstance.remove(mapMarkers)
  mapMarkers = []
}

async function renderAmap() {
  if (!hasAmapKey.value) return
  await nextTick()
  if (!mapEl.value || !window.AMap) return
  const centerPoint = runnerPoint.value || pickupPoint.value || deliveryPoint.value
  const center = centerPoint
    ? [centerPoint.longitude, centerPoint.latitude]
    : [defaultMapLongitude, defaultMapLatitude]
  if (!mapInstance) {
    mapInstance = new window.AMap.Map(mapEl.value, {
      zoom: 16,
      center,
      resizeEnable: true,
    })
  } else {
    clearMapMarkers()
    if (!routePanelVisible.value) {
      mapInstance.setCenter(center)
    }
  }
  const markers = []
  if (pickupPoint.value) markers.push(createMarker(pickupPoint.value, '取', 'red'))
  if (deliveryPoint.value) markers.push(createMarker(deliveryPoint.value, '达', 'blue'))
  if (runnerPoint.value) markers.push(createMarker(runnerPoint.value, '跑', 'green'))
  if (markers.length) {
    mapInstance.add(markers)
    mapMarkers = markers
  }
  if (markers.length > 1 && !routePanelVisible.value) {
    mapInstance.setFitView(markers, false, [40, 40, 40, 40])
  }
  mapReady.value = true
}

function convertGpsToAmap(longitude: number, latitude: number) {
  return new Promise<{ longitude: number; latitude: number }>((resolve) => {
    if (!window.AMap?.convertFrom) {
      resolve({ longitude, latitude })
      return
    }
    window.AMap.convertFrom([longitude, latitude], 'gps', (status: string, result: any) => {
      const point = Array.isArray(result?.locations) ? getLngLat(result.locations[0]) : undefined
      resolve(status === 'complete' && point ? point : { longitude, latitude })
    })
  })
}

function getBrowserPosition(): Promise<GeolocationPosition> {
  if (!navigator.geolocation) {
    return Promise.reject(new Error('当前浏览器不支持定位'))
  }
  const isLocalhost = ['localhost', '127.0.0.1'].includes(window.location.hostname)
  if (!window.isSecureContext && !isLocalhost) {
    return Promise.reject(new Error('浏览器定位通常需要 HTTPS 或 localhost 环境'))
  }
  return new Promise((resolve, reject) => {
    navigator.geolocation.getCurrentPosition(resolve, (error) => {
      const messageMap: Record<number, string> = {
        1: '你拒绝了浏览器定位授权',
        2: '暂时无法获取当前位置',
        3: '定位超时，请稍后再试',
      }
      reject(new Error(messageMap[error.code] || error.message || '定位失败'))
    }, {
      enableHighAccuracy: true,
      timeout: 10000,
      maximumAge: 5000,
    })
  })
}

async function getAmapPositionForReport() {
  if (!hasAmapKey.value) throw new Error('未配置 VITE_AMAP_KEY')
  await ensureAmapPlugins(['AMap.Geolocation'])
  return new Promise<{ latitude: number; longitude: number; accuracy?: number; source: string }>((resolve, reject) => {
    const geolocation = new window.AMap.Geolocation({
      enableHighAccuracy: true,
      timeout: 10000,
      convert: true,
      showButton: false,
      showMarker: false,
      showCircle: false,
    })
    geolocation.getCurrentPosition((status: string, result: any) => {
      const point = getLngLat(result?.position)
      if (status !== 'complete' || !point) {
        reject(new Error(result?.message || '高德定位失败'))
        return
      }
      resolve({
        latitude: point.latitude,
        longitude: point.longitude,
        accuracy: Number(result.accuracy || 0),
        source: 'AMAP',
      })
    })
  })
}

async function getPositionForReport() {
  try {
    return await getAmapPositionForReport()
  } catch {
    await loadAmapScript()
    const position = await getBrowserPosition()
    const converted = await convertGpsToAmap(position.coords.longitude, position.coords.latitude)
    return {
      latitude: converted.latitude,
      longitude: converted.longitude,
      accuracy: position.coords.accuracy,
      source: 'BROWSER',
    }
  }
}

async function loadLocation(silent = false) {
  if (!canShowLocation.value) {
    location.value = null
    return
  }
  if (!silent) loading.value = true
  errorText.value = ''
  try {
    if (isAssignedRunner.value || canFetchSharedLocation.value || (props.currentUser.role === 'RUNNER' && isActiveOrder.value)) {
      try {
        location.value = await fetchRunnerLocation(props.order.id)
      } catch {
        location.value = null
      }
    }
    if (hasAmapKey.value) {
      await loadAmapScript()
      if (shouldResolveOrderPoints(silent)) {
        await geocodeOrderAddresses()
      }
      await renderAmap()
    }
  } catch (error) {
    errorText.value = error instanceof Error ? error.message : '位置加载失败'
  } finally {
    loading.value = false
  }
}

async function locateCurrentRunner(showLoading = true) {
  if (!canNavigateInPage.value) return
  if (showLoading) reporting.value = true
  errorText.value = ''
  try {
    const position = await getPositionForReport()
    location.value = {
      id: 0,
      orderId: props.order.id,
      runnerId: props.currentUser.id,
      latitude: position.latitude,
      longitude: position.longitude,
      accuracy: Number(position.accuracy || 0),
      source: position.source,
      lastReportTime: new Date().toISOString(),
    }
    await renderAmap()
  } catch (error) {
    errorText.value = error instanceof Error ? error.message : '当前位置获取失败'
  } finally {
    if (showLoading) reporting.value = false
  }
}

async function ensureRunnerPointForNavigation() {
  if (runnerPoint.value) return true
  if (!isPreviewNavigation.value) return false
  await locateCurrentRunner(false)
  return Boolean(runnerPoint.value)
}

async function reportOnce(showLoading = true) {
  if (!isAssignedRunner.value) return
  if (showLoading) reporting.value = true
  errorText.value = ''
  try {
    const position = await getPositionForReport()
    location.value = await reportRunnerLocation(props.order.id, {
      latitude: position.latitude,
      longitude: position.longitude,
      accuracy: position.accuracy,
      source: position.source,
    })
    await renderAmap()
  } catch (error) {
    errorText.value = error instanceof Error ? error.message : '位置上报失败'
    sharing.value = false
    if (shareTimer) window.clearInterval(shareTimer)
    shareTimer = undefined
  } finally {
    if (showLoading) reporting.value = false
  }
}

async function startSharing() {
  if (!isAssignedRunner.value || sharing.value) return
  sharing.value = true
  await reportOnce(false)
  if (!sharing.value) return
  if (shareTimer) window.clearInterval(shareTimer)
  shareTimer = window.setInterval(() => {
    void reportOnce(false)
  }, 10000)
}

function stopSharing() {
  sharing.value = false
  if (shareTimer) window.clearInterval(shareTimer)
  shareTimer = undefined
}

function clearRoute() {
  routeSummary.value = ''
  routeErrorText.value = ''
  routePanelVisible.value = false
  if (ridingInstance?.clear) {
    ridingInstance.clear()
  }
  if (routePanelEl.value) {
    routePanelEl.value.innerHTML = ''
  }
  void renderAmap()
}

async function planRouteInPage(target: MapPoint | null, silent = false) {
  if (!target) {
    ElMessage.warning('该地址还没有解析出坐标，暂时无法导航')
    return
  }
  if (!await ensureRunnerPointForNavigation()) {
    ElMessage.warning(isPreviewNavigation.value ? '请先定位当前位置，再进行页面内导航' : '请先让跑腿员上报当前位置，再进行页面内导航')
    return
  }
  navigating.value = true
  routeErrorText.value = ''
  routePanelVisible.value = true
  try {
    await ensureAmapPlugins(['AMap.Riding'])
    await nextTick()
    if (!mapInstance) {
      await renderAmap()
    }
    if (!mapInstance) {
      throw new Error('地图还没有初始化完成')
    }
    if (routePanelEl.value) {
      routePanelEl.value.innerHTML = ''
    }
    if (ridingInstance?.clear) {
      ridingInstance.clear()
    }
    ridingInstance = new window.AMap.Riding({
      map: mapInstance,
      panel: routePanelEl.value || undefined,
      hideMarkers: true,
      autoFitView: true,
    })
    const currentRunnerPoint = runnerPoint.value
    if (!currentRunnerPoint) {
      throw new Error('当前位置还没有获取成功')
    }
    const from = [currentRunnerPoint.longitude, currentRunnerPoint.latitude]
    const to = [target.longitude, target.latitude]
    await new Promise<void>((resolve, reject) => {
      let settled = false
      const timer = window.setTimeout(() => {
        if (settled) return
        settled = true
        reject(new Error('AMap.Riding 超时，请稍后重试'))
      }, amapCallbackTimeoutMs)
      ridingInstance.search(from, to, (status: string, result: any) => {
        if (settled) return
        settled = true
        window.clearTimeout(timer)
        if (status !== 'complete') {
          reject(new Error(result?.info || '高德路线规划失败'))
          return
        }
        const route = Array.isArray(result?.routes) ? result.routes[0] : undefined
        routeSummary.value = `${target.name}：约 ${formatRouteDistance(route?.distance)}，骑行 ${formatRouteDuration(route?.time)}`
        resolve()
      })
    })
    if (!silent) {
      ElMessage.success('已在页面内生成路线')
    }
  } catch (error) {
    routeErrorText.value = error instanceof Error ? error.message : '页面内导航失败'
  } finally {
    navigating.value = false
  }
}

function startPolling() {
  if (pollTimer) window.clearInterval(pollTimer)
  void loadLocation()
  pollTimer = window.setInterval(() => {
    void loadLocation(true)
  }, 8000)
}

watch(
  () => [props.active, props.order.id, props.order.status],
  () => {
    clearTimers()
    sharing.value = false
    pickupPoint.value = null
    deliveryPoint.value = null
    routeSummary.value = ''
    routeErrorText.value = ''
    routePanelVisible.value = false
    mapReady.value = false
    if (props.active && canShowLocation.value) {
      if (isAssignedRunner.value) {
        startPolling()
        void startSharing()
      } else if (canFetchSharedLocation.value) {
        startPolling()
      } else {
        void loadLocation()
      }
    }
  },
  { immediate: true },
)

watch([location, pickupPoint, deliveryPoint], () => {
  void renderAmap()
})

watch(() => props.externalNavTarget, (target) => {
  if (target && target.latitude && target.longitude) {
    planRouteInPage({ longitude: target.longitude, latitude: target.latitude, name: '加带地址', address: target.address }, false)
    emit('update:externalNavTarget', null)
  }
})

onBeforeUnmount(() => {
  clearTimers()
  if (mapInstance) {
    clearMapMarkers()
    mapInstance.destroy()
    mapInstance = null
  }
  ridingInstance = null
})
</script>

<template>
  <section class="drawer-block runner-location-panel">
    <div class="block-title-row">
      <h3>跑腿员定位与导航</h3>
      <el-button size="small" :icon="Refresh" :loading="loading || geocoding" @click="loadLocation()">刷新</el-button>
    </div>

    <el-alert
      v-if="!canShowLocation"
      title="跑腿员接单后，学生可在这里查看跑腿员当前位置。"
      type="info"
      :closable="false"
      show-icon
    />
    <template v-else>
      <el-alert
        v-if="isPreviewNavigation"
        class="preview-navigation-hint"
        title="当前为接单前预览导航，只使用你的本地定位，不会向该任务共享位置。"
        type="info"
        :closable="false"
        show-icon
      />
      <div class="runner-map-shell" v-loading="loading || geocoding">
        <div v-if="hasAmapKey" ref="mapEl" class="amap-canvas" />
        <div v-else class="mock-campus-map">
          <div class="map-road map-road-a" />
          <div class="map-road map-road-b" />
          <div class="mock-pin pickup"><el-icon><Location /></el-icon><span>取</span></div>
          <div class="mock-pin delivery"><el-icon><Aim /></el-icon><span>达</span></div>
          <div class="mock-pin runner" :class="{ 'is-empty': !location }"><el-icon><Location /></el-icon><span>跑</span></div>
        </div>

        <div class="location-side">
          <div class="location-row">
            <span>取件点</span>
            <strong>{{ pickupAddressText }}</strong>
          </div>
          <div class="location-row">
            <span>送达点</span>
            <strong>{{ deliveryAddressText }}</strong>
          </div>
          <div class="location-row">
            <span>跑腿员坐标</span>
            <strong>{{ locationSummary }}</strong>
          </div>
          <div class="location-row">
            <span>定位精度</span>
            <strong>{{ location ? `${Number(location.accuracy || 0).toFixed(0)} 米` : '-' }}</strong>
          </div>
          <div class="location-row">
            <span>最后更新</span>
            <strong>{{ lastReportText }}</strong>
          </div>
          <div v-if="canNavigateInPage" class="navigation-actions">
            <el-button size="small" :icon="Aim" :loading="reporting" @click="locateCurrentRunner">
              定位当前位置
            </el-button>
            <el-button
              size="small"
              type="primary"
              plain
              :loading="navigating || reporting"
              :disabled="!pickupPoint || (!runnerPoint && !isPreviewNavigation)"
              @click="planRouteInPage(pickupPoint)"
            >
              页面导航到取件点
            </el-button>
            <el-button
              size="small"
              type="success"
              plain
              :loading="navigating || reporting"
              :disabled="!deliveryPoint || (!runnerPoint && !isPreviewNavigation)"
              @click="planRouteInPage(deliveryPoint)"
            >
              页面导航到送达点
            </el-button>
          </div>
          <div v-if="routePanelVisible || routeSummary || routeErrorText" class="route-plan-box">
            <div class="route-plan-title">
              <strong>{{ routeSummary || '路线规划中...' }}</strong>
              <el-button v-if="routePanelVisible || routeSummary" link size="small" @click="clearRoute">清除</el-button>
            </div>
            <div ref="routePanelEl" class="route-step-panel" />
            <el-alert v-if="routeErrorText" :title="routeErrorText" type="warning" :closable="false" show-icon />
          </div>
          <el-tag v-if="!hasAmapKey" type="warning" effect="plain">未配置 VITE_AMAP_KEY，已使用模拟校园地图</el-tag>
          <el-tag v-else-if="geocoding" type="info" effect="plain">正在解析订单地址...</el-tag>
          <el-tag v-else-if="!mapReady && location" type="info" effect="plain">地图加载中</el-tag>
        </div>
      </div>

      <el-empty
        v-if="!location && !loading"
        :description="emptyLocationText"
        :image-size="72"
      />
      <el-alert v-if="geocodeErrorText" class="drawer-hint" :title="geocodeErrorText" type="warning" :closable="false" show-icon />
      <el-alert v-if="errorText" class="drawer-hint" :title="errorText" type="warning" :closable="false" show-icon />

      <div v-if="isAssignedRunner" class="location-actions">
        <el-button v-if="!sharing" size="small" type="primary" :icon="VideoPlay" :loading="reporting" @click="startSharing">开始共享位置</el-button>
        <el-button v-else size="small" type="warning" :icon="Close" @click="stopSharing">停止共享位置</el-button>
        <el-button size="small" :icon="Aim" :loading="reporting" @click="reportOnce">立即上报一次</el-button>
      </div>
      <el-alert
        v-else-if="canTrackRunner && (isAdmin || isActiveOrder)"
        class="drawer-hint"
        :title="isAdmin && !isActiveOrder ? '该任务当前不是进行中状态，暂不刷新实时位置。' : '正在查看跑腿员共享的位置状态，系统会自动刷新。'"
        type="success"
        :closable="false"
        show-icon
      />
    </template>
  </section>
</template>
