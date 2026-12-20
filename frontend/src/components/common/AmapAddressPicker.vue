<script setup lang="ts">
import { Aim, Location, Search } from '@element-plus/icons-vue'
import { computed, nextTick, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { formatDistanceLabel, sortByNearestDistance } from '../../utils/addressSuggestionRules'

declare global {
  interface Window {
    AMap?: any
    _AMapSecurityConfig?: {
      securityJsCode?: string
    }
    __campusErrandAmapLoader?: Promise<void>
  }
}

export interface AmapPickedAddress {
  address: string
  label: string
  subtitle?: string
  latitude?: number
  longitude?: number
  distance?: number
}

interface MapPoint {
  longitude: number
  latitude: number
}

interface PoiOption extends AmapPickedAddress {
  id: string
}

const props = defineProps<{
  modelValue: boolean
  title?: string
  initialKeyword?: string
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  select: [value: AmapPickedAddress]
}>()

const amapKey = String(import.meta.env.VITE_AMAP_KEY || '').trim()
const amapSecurityCode = String(import.meta.env.VITE_AMAP_SECURITY_CODE || '').trim()
const amapWebServiceKey = String(import.meta.env.VITE_AMAP_WEB_SERVICE_KEY || '').trim()
const amapCity = String(import.meta.env.VITE_AMAP_CITY || '南昌').trim()
const campusName = String(import.meta.env.VITE_AMAP_CAMPUS_NAME || '华东交通大学').trim()
const searchRadius = Number(import.meta.env.VITE_NEARBY_SEARCH_RADIUS || 3000)
const inputTipSearchRadius = Math.min(searchRadius, 1500)
const expandedSearchRadius = Math.max(searchRadius * 2, 5000)
const defaultMapLongitude = Number(import.meta.env.VITE_AMAP_DEFAULT_LNG || 115.893528)
const defaultMapLatitude = Number(import.meta.env.VITE_AMAP_DEFAULT_LAT || 28.676493)
const nearbyPoiLimit = 6
const webServiceResultLimit = Number(import.meta.env.VITE_NEARBY_RESULT_LIMIT || 30)
const defaultPoiKeywords = ['学生公寓', '学生宿舍', '宿舍', '公寓', '教学楼', '食堂', '超市', '便利店', '快递', '打印']
const clickedPoiKeywords = ['学生公寓', '学生宿舍', '宿舍', '公寓', '教学楼', '食堂', '超市', '便利店', '快递', '打印']
const clickedPoiRadius = 180
const mapEl = ref<HTMLDivElement | null>(null)
const keyword = ref('')
const loading = ref(false)
const errorText = ref('')
const selected = ref<AmapPickedAddress | null>(null)
const currentPoint = ref<MapPoint | null>(null)
const poiOptions = ref<PoiOption[]>([])
let mapInstance: any = null
let marker: any = null
let mapRequestId = 0
let selectionRequestId = 0
let nearbySearchRequestId = 0
let lastHotspotClickAt = 0

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value),
})
const hasAmapKey = computed(() => Boolean(amapKey))

function normalizeAddress(value: string) {
  return value.trim().replace(/\s+/g, ' ')
}

function cleanAmapRelativeAddress(value: string) {
  return normalizeAddress(value)
    .replace(/(?:东北|东南|西北|西南|东|南|西|北)(?:约)?\d+(?:\.\d+)?(?:米|m)$/i, '')
    .replace(/[，,、\s]+$/g, '')
}

function formatCoordinate(value?: number) {
  return Number.isFinite(value) ? Number(value).toFixed(6) : ''
}

function formatPointCoordinate(value: { longitude?: number, latitude?: number }) {
  const longitude = formatCoordinate(value.longitude)
  const latitude = formatCoordinate(value.latitude)
  return longitude && latitude ? `经度 ${longitude}，纬度 ${latitude}` : ''
}

function getLngLat(point: any) {
  if (typeof point === 'string') {
    const [longitudeText, latitudeText] = point.split(',')
    const longitude = Number(longitudeText)
    const latitude = Number(latitudeText)
    if (!Number.isFinite(longitude) || !Number.isFinite(latitude)) return undefined
    return { longitude, latitude }
  }
  const longitude = Number(typeof point?.getLng === 'function' ? point.getLng() : point?.lng)
  const latitude = Number(typeof point?.getLat === 'function' ? point.getLat() : point?.lat)
  if (!Number.isFinite(longitude) || !Number.isFinite(latitude)) return undefined
  return { longitude, latitude }
}

function calculateDistanceMeters(from: MapPoint, to: MapPoint) {
  const earthRadius = 6371000
  const fromLatitude = from.latitude * Math.PI / 180
  const toLatitude = to.latitude * Math.PI / 180
  const latitudeDelta = (to.latitude - from.latitude) * Math.PI / 180
  const longitudeDelta = (to.longitude - from.longitude) * Math.PI / 180
  const halfChord = Math.sin(latitudeDelta / 2) ** 2
    + Math.cos(fromLatitude) * Math.cos(toLatitude) * Math.sin(longitudeDelta / 2) ** 2
  return earthRadius * 2 * Math.atan2(Math.sqrt(halfChord), Math.sqrt(1 - halfChord))
}

function getHotspotName(event: any) {
  return normalizeAddress(String(event?.name || event?.poi?.name || event?.data?.name || ''))
}

function getHotspotId(event: any) {
  return normalizeAddress(String(event?.id || event?.poi?.id || event?.data?.id || ''))
}

function getFirstNamedLocation(items: any[]) {
  const item = items.find((value) => normalizeAddress(String(value?.name || '')))
  return item ? normalizeAddress(String(item.name)) : ''
}

function buildPickedAddress(regeocode: any, point: MapPoint): AmapPickedAddress {
  const formattedAddress = normalizeAddress(String(regeocode.formattedAddress || ''))
  const poiName = getFirstNamedLocation(Array.isArray(regeocode.pois) ? regeocode.pois : [])
  const aoiName = getFirstNamedLocation(Array.isArray(regeocode.aois) ? regeocode.aois : [])
  const detailName = poiName || aoiName
  const address = detailName && !formattedAddress.includes(detailName)
    ? `${detailName}，${formattedAddress}`
    : formattedAddress || detailName

  return {
    address,
    label: detailName || address || '地图选点',
    subtitle: formattedAddress || '地图选点',
    latitude: point.latitude,
    longitude: point.longitude,
  }
}

function enhancePickedAddress(address: AmapPickedAddress, poi: PoiOption | null): AmapPickedAddress {
  if (!poi?.address) return address
  const poiAddress = normalizeAddress(poi.address)
  const baseAddress = normalizeAddress(address.address)
  return {
    ...address,
    address: baseAddress && !baseAddress.includes(poiAddress) ? `${poiAddress}，${baseAddress}` : poiAddress || baseAddress,
    label: poi.label || address.label,
    subtitle: baseAddress || poi.subtitle,
    distance: poi.distance,
  }
}

function loadAmapScript() {
  if (!amapKey) return Promise.reject(new Error('未配置 VITE_AMAP_KEY，无法打开高德地图选择器'))
  if (window.AMap) return Promise.resolve()
  if (window.__campusErrandAmapLoader) return window.__campusErrandAmapLoader
  if (amapSecurityCode) {
    window._AMapSecurityConfig = { securityJsCode: amapSecurityCode }
  }
  window.__campusErrandAmapLoader = new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = `https://webapi.amap.com/maps?v=2.0&key=${encodeURIComponent(amapKey)}`
    script.async = true
    script.onload = () => resolve()
    script.onerror = () => reject(new Error('高德地图脚本加载失败'))
    document.head.appendChild(script)
  })
  return window.__campusErrandAmapLoader
}

async function ensureAmapPlugins(plugins: string[]) {
  await loadAmapScript()
  await new Promise<void>((resolve) => {
    window.AMap.plugin(plugins, () => resolve())
  })
}

function reverseGeocode(point: MapPoint): Promise<AmapPickedAddress> {
  return new Promise((resolve, reject) => {
    const geocoder = new window.AMap.Geocoder({ radius: 1000, extensions: 'all' })
    geocoder.getAddress([point.longitude, point.latitude], (status: string, result: any) => {
      if (status === 'complete' && result?.regeocode) {
        resolve(buildPickedAddress(result.regeocode, point))
        return
      }
      reject(new Error('该位置暂时无法解析为详细地址'))
    })
  })
}

function geocodeKeyword(text: string): Promise<MapPoint | null> {
  const keywordText = normalizeAddress(text)
  if (!keywordText) return Promise.resolve(null)
  return new Promise((resolve) => {
    const geocoder = new window.AMap.Geocoder({
      city: amapCity || undefined,
      extensions: 'base',
    })
    const keywordWithCampus = keywordText.includes(campusName) ? keywordText : `${campusName} ${keywordText}`
    geocoder.getLocation(keywordWithCampus, (status: string, result: any) => {
      const first = Array.isArray(result?.geocodes) ? result.geocodes[0] : undefined
      const point = getLngLat(first?.location)
      resolve(status === 'complete' && point ? point : null)
    })
  })
}

function setMarker(point: MapPoint) {
  if (!mapInstance || !window.AMap) return
  const position = [point.longitude, point.latitude]
  if (!marker) {
    marker = new window.AMap.Marker({ position })
    mapInstance.add(marker)
  } else {
    marker.setPosition(position)
  }
  mapInstance.setCenter(position)
}

function bindMapClick() {
  if (!mapInstance) return
  mapInstance.on('hotspotclick', (event: any) => {
    lastHotspotClickAt = Date.now()
    void selectHotspot(event)
  })
  mapInstance.on('click', (event: any) => {
    if (Date.now() - lastHotspotClickAt < 300) return
    const pointOnMap = getLngLat(event.lnglat)
    if (pointOnMap) void selectPoint(pointOnMap, true)
  })
}

function ensureMapInstance(point: MapPoint) {
  const position = [point.longitude, point.latitude]
  if (mapInstance) {
    mapInstance.setZoomAndCenter?.(16, position)
    if (typeof mapInstance.setZoomAndCenter !== 'function') {
      mapInstance.setZoom(16)
      mapInstance.setCenter(position)
    }
    return
  }
  mapInstance = new window.AMap.Map(mapEl.value, {
    zoom: 16,
    center: position,
    resizeEnable: true,
    isHotspot: true,
  })
  bindMapClick()
}

function getHotspotDetail(id: string): Promise<PoiOption | null> {
  if (!id) return Promise.resolve(null)
  return new Promise((resolve) => {
    const placeSearch = new window.AMap.PlaceSearch({
      city: amapCity || undefined,
      extensions: 'all',
    })
    placeSearch.getDetails(id, (status: string, result: any) => {
      const first = Array.isArray(result?.poiList?.pois) ? result.poiList.pois[0] : undefined
      resolve(status === 'complete' && first ? mapPoi(first) : null)
    })
  })
}

async function selectHotspot(event: any) {
  const requestId = ++selectionRequestId
  const hotspotName = getHotspotName(event)
  const hotspotId = getHotspotId(event)
  const hotspotPoint = getLngLat(event?.lnglat)
  if (!hotspotName && !hotspotPoint) return
  loading.value = true
  errorText.value = ''
  try {
    await ensureAmapPlugins(['AMap.PlaceSearch'])
    const detail = await getHotspotDetail(hotspotId)
    if (requestId !== selectionRequestId) return
    const point = detail?.longitude && detail?.latitude
      ? { longitude: Number(detail.longitude), latitude: Number(detail.latitude) }
      : hotspotPoint
    if (!point) return
    const label = hotspotName || detail?.label || '地图热点'
    const detailAddress = normalizeAddress(String(detail?.address || detail?.subtitle || ''))
    const address = detailAddress && !detailAddress.includes(label) ? `${label}，${detailAddress}` : detailAddress || label
    selected.value = {
      address,
      label,
      subtitle: detailAddress || '地图热点',
      distance: detail?.distance,
      latitude: point.latitude,
      longitude: point.longitude,
    }
    currentPoint.value = point
    setMarker(point)
    await searchNearby()
  } catch (error) {
    if (requestId !== selectionRequestId) return
    errorText.value = error instanceof Error ? error.message : '地图热点选点失败'
  } finally {
    if (requestId === selectionRequestId) loading.value = false
  }
}

async function selectPoint(point: MapPoint, refreshNearby = false) {
  const requestId = ++selectionRequestId
  loading.value = true
  errorText.value = ''
  try {
    const address = await reverseGeocode(point)
    const precisePoi = await searchPrecisePoiNearPoint(point)
    if (requestId !== selectionRequestId) return
    selected.value = enhancePickedAddress(address, precisePoi)
    currentPoint.value = point
    setMarker(point)
    if (refreshNearby) await searchNearby()
  } catch (error) {
    if (requestId !== selectionRequestId) return
    errorText.value = error instanceof Error ? error.message : '地图选点失败'
  } finally {
    if (requestId === selectionRequestId) loading.value = false
  }
}

function locateCurrentPosition(): Promise<MapPoint> {
  return new Promise((resolve, reject) => {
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
      if (status === 'complete' && point) {
        resolve(point)
        return
      }
      reject(new Error(result?.message || '高德定位失败，请在地图上手动选择'))
    })
  })
}

function mapPoi(poi: any): PoiOption {
  const point = getLngLat(poi.location)
  const distance = Number(poi.distance)
  const poiAddress = cleanAmapRelativeAddress(String(poi.address || poi.district || ''))
  const name = normalizeAddress(String(poi.name || ''))
  return {
    id: String(poi.id || `${name}-${poi.location}`),
    label: name,
    address: poiAddress ? `${name}，${poiAddress}` : name,
    subtitle: poiAddress || '附近地点',
    distance,
    latitude: point?.latitude,
    longitude: point?.longitude,
  }
}

function buildContextualPoiKeywords(address?: AmapPickedAddress | null) {
  const text = normalizeAddress(`${address?.label || ''} ${address?.address || ''} ${address?.subtitle || ''}`)
  const words = new Set<string>()
  const match = text.match(/(\d+)\s*栋/)
  if (match) {
    const buildingNo = Number(match[1])
    for (const nearby of [buildingNo - 2, buildingNo - 1, buildingNo + 1, buildingNo + 2]) {
      if (nearby <= 0) continue
      words.add(`${nearby}栋`)
      words.add(`学生公寓${nearby}栋`)
      words.add(`学生宿舍${nearby}栋`)
      words.add(`宿舍${nearby}栋`)
    }
    words.add('学生公寓')
    words.add('学生宿舍')
    words.add('宿舍')
  }
  return Array.from(words)
}

function buildDormitoryInputTipKeywords(address?: AmapPickedAddress | null) {
  const text = normalizeAddress(`${address?.label || ''} ${address?.address || ''} ${address?.subtitle || ''}`)
  const words = new Set<string>()
  const match = text.match(/(\d+)\s*栋/)
  if (match) {
    const buildingNo = Number(match[1])
    for (let nearby = buildingNo - 2; nearby <= buildingNo + 2; nearby += 1) {
      if (nearby <= 0) continue
      words.add(`南区学生公寓${nearby}栋`)
    }
  }
  words.add(`${campusName}双港东校区南区学生公寓`)
  words.add('南区学生公寓')
  words.add('学生公寓')
  words.add('学生宿舍')
  return Array.from(words)
}

function normalizePoiIdentity(value: string) {
  return normalizeAddress(value)
    .replace(/\s*[·路]\s*\d+(?:\.\d+)?(?:km|m)?$/i, '')
    .toLowerCase()
}

function getPoiNamePart(value?: string) {
  return normalizePoiIdentity(String(value || '').split(/[，,]/)[0] || '')
}

function getBuildingNumber(value: string) {
  const match = value.match(/(\d+)\s*(?:栋|号楼)/)
  return match ? Number(match[1]) : null
}

function isDormitoryLocationName(value: string) {
  return /学生公寓|学生宿舍|宿舍|公寓/.test(value)
}

function isSamePickedLocationName(selectedText: string, itemText: string) {
  if (!selectedText || !itemText) return false
  if (selectedText === itemText) return true
  const selectedBuildingNumber = getBuildingNumber(selectedText)
  const itemBuildingNumber = getBuildingNumber(itemText)
  return selectedBuildingNumber !== null
    && itemBuildingNumber !== null
    && selectedBuildingNumber === itemBuildingNumber
    && isDormitoryLocationName(selectedText)
    && isDormitoryLocationName(itemText)
}

function isSpecificPoiName(value: string) {
  const genericNames = new Set(['地图选点', '地图热点', '附近地点', '学生公寓', '学生宿舍', '宿舍', '公寓', '教学楼', '食堂', '超市', '便利店', '快递', '打印'])
  return /\d+\s*栋/.test(value) || (value.length >= 4 && !genericNames.has(value))
}

function isCurrentSelectedPoi(item: PoiOption, address?: AmapPickedAddress | null) {
  if (!address) return false
  const selectedTexts = [
    getPoiNamePart(address.label),
    getPoiNamePart(address.address),
  ].filter(isSpecificPoiName)
  const itemTexts = [
    getPoiNamePart(item.label),
    getPoiNamePart(item.address),
  ].filter(Boolean)
  if (selectedTexts.some((selectedText) => itemTexts.some((itemText) => isSamePickedLocationName(selectedText, itemText)))) {
    return true
  }
  const sameLongitude = Number.isFinite(item.longitude) && Number.isFinite(address.longitude)
    && Math.abs(Number(item.longitude) - Number(address.longitude)) < 0.00001
  const sameLatitude = Number.isFinite(item.latitude) && Number.isFinite(address.latitude)
    && Math.abs(Number(item.latitude) - Number(address.latitude)) < 0.00001
  return sameLongitude && sameLatitude
}

function mapInputTip(tip: any, point: MapPoint): PoiOption | null {
  const tipPoint = getLngLat(tip?.location)
  const name = normalizeAddress(String(tip?.name || ''))
  if (!tipPoint || !name) return null
  const distance = Math.round(calculateDistanceMeters(point, tipPoint))
  const tipAddress = cleanAmapRelativeAddress(String(tip?.address || tip?.district || ''))
  return {
    id: String(tip?.id || `tip-${name}-${tipPoint.longitude}-${tipPoint.latitude}`),
    label: name,
    address: tipAddress ? `${name}，${tipAddress}` : name,
    subtitle: tipAddress || '地图地点',
    distance,
    latitude: tipPoint.latitude,
    longitude: tipPoint.longitude,
  }
}

async function searchAmapInputTips(text: string) {
  const keywordText = normalizeAddress(text)
  if (!amapWebServiceKey || !keywordText) return []
  try {
    const params = new URLSearchParams({
      key: amapWebServiceKey,
      keywords: keywordText,
      city: amapCity || '全国',
      citylimit: amapCity ? 'true' : 'false',
      datatype: 'all',
    })
    const response = await fetch(`https://restapi.amap.com/v3/assistant/inputtips?${params.toString()}`)
    if (!response.ok) return []
    const result = await response.json()
    return result?.status === '1' && Array.isArray(result?.tips) ? result.tips.slice(0, webServiceResultLimit) : []
  } catch {
    return []
  }
}

async function searchInputTipsNearPoint(words: string[], point: MapPoint, radius: number) {
  const uniqueWords = Array.from(new Set(words.map(normalizeAddress).filter(Boolean)))
  if (!uniqueWords.length) return []
  const groups = await Promise.all(uniqueWords.map(async (word) => {
    const tips = await searchAmapInputTips(word)
    return tips
      .map((tip: any) => mapInputTip(tip, point))
      .filter((item: PoiOption | null): item is PoiOption => Boolean(item))
      .filter((item: PoiOption) => !Number.isFinite(item.distance) || Number(item.distance) <= radius)
  }))
  return groups.flat()
}

async function searchPrecisePoiNearPoint(point: MapPoint) {
  await ensureAmapPlugins(['AMap.PlaceSearch'])
  const center = [point.longitude, point.latitude]
  const groups = await Promise.all(clickedPoiKeywords.map((word) => new Promise<PoiOption[]>((resolve) => {
    const placeSearch = new window.AMap.PlaceSearch({
      city: amapCity || undefined,
      pageSize: 3,
      pageIndex: 1,
      extensions: 'base',
    })
    placeSearch.searchNearBy(word, center, clickedPoiRadius, (status: string, result: any) => {
      if (status !== 'complete' || !Array.isArray(result?.poiList?.pois)) {
        resolve([])
        return
      }
      resolve(result.poiList.pois.map(mapPoi))
    })
  })))
  return sortByNearestDistance(groups.flat()).find((item) => Number(item.distance) <= clickedPoiRadius) || null
}

async function searchPoisNearPoint(words: string[], point: MapPoint, radius: number) {
  const center = [point.longitude, point.latitude]
  const groups = await Promise.all(words.map((word) => new Promise<PoiOption[]>((resolve) => {
    const placeSearch = new window.AMap.PlaceSearch({
      city: amapCity || undefined,
      pageSize: nearbyPoiLimit,
      pageIndex: 1,
      extensions: 'base',
    })
    placeSearch.searchNearBy(word, center, radius, (status: string, result: any) => {
      if (status !== 'complete' || !Array.isArray(result?.poiList?.pois)) {
        resolve([])
        return
      }
      resolve(result.poiList.pois.map(mapPoi))
    })
  })))
  return groups.flat()
}

async function searchNearby(text = keyword.value) {
  const point = currentPoint.value
  const selectedAddress = selected.value
  if (!point) return
  const requestId = ++nearbySearchRequestId
  const query = normalizeAddress(text)
  const inputTipItems = await searchInputTipsNearPoint(
    query ? [query] : buildDormitoryInputTipKeywords(selectedAddress),
    point,
    query ? expandedSearchRadius : inputTipSearchRadius,
  )
  const words = query
    ? [query]
    : Array.from(new Set([...buildContextualPoiKeywords(selectedAddress), ...defaultPoiKeywords]))
  const bestByAddress = new Map<string, PoiOption>()

  function addCandidateItems(items: PoiOption[]) {
    for (const item of items) {
      if (isCurrentSelectedPoi(item, selectedAddress)) continue
      const key = normalizeAddress(item.address).toLowerCase()
      const old = bestByAddress.get(key)
      const nextDistance = Number.isFinite(item.distance) ? Number(item.distance) : Number.POSITIVE_INFINITY
      const oldDistance = old && Number.isFinite(old.distance) ? Number(old.distance) : Number.POSITIVE_INFINITY
      if (!old || nextDistance < oldDistance) bestByAddress.set(key, item)
    }
  }

  addCandidateItems(inputTipItems)
  if (query || bestByAddress.size < nearbyPoiLimit) {
    await ensureAmapPlugins(['AMap.PlaceSearch'])
    addCandidateItems(await searchPoisNearPoint(words, point, searchRadius))
    if (bestByAddress.size < nearbyPoiLimit) {
      addCandidateItems(await searchPoisNearPoint(words, point, expandedSearchRadius))
    }
  }
  if (requestId !== nearbySearchRequestId) return
  poiOptions.value = sortByNearestDistance(Array.from(bestByAddress.values())).slice(0, nearbyPoiLimit)
}

function choosePoi(item: PoiOption) {
  selected.value = item
  if (Number.isFinite(item.longitude) && Number.isFinite(item.latitude)) {
    currentPoint.value = { longitude: Number(item.longitude), latitude: Number(item.latitude) }
    setMarker(currentPoint.value)
  }
}

function confirmSelection() {
  if (!selected.value?.address) {
    ElMessage.warning('请先在地图上选择一个地址')
    return
  }
  emit('select', selected.value)
  visible.value = false
}

async function buildInitialPoint(preferCurrentLocation = true) {
  if (preferCurrentLocation) {
    try {
      return await locateCurrentPosition()
    } catch {
      // If precise location is unavailable, continue with typed text or the default map center.
    }
  }
  const keywordPoint = await geocodeKeyword(props.initialKeyword || '')
  return keywordPoint || { longitude: defaultMapLongitude, latitude: defaultMapLatitude }
}

async function initializeMap(preferCurrentLocation = true) {
  if (!visible.value || !hasAmapKey.value) return
  const requestId = ++mapRequestId
  loading.value = true
  errorText.value = ''
  keyword.value = props.initialKeyword || ''
  try {
    await ensureAmapPlugins(['AMap.Geolocation', 'AMap.Geocoder', 'AMap.PlaceSearch'])
    if (requestId !== mapRequestId) return
    await nextTick()
    if (!mapEl.value) return
    const point = await buildInitialPoint(preferCurrentLocation)
    if (requestId !== mapRequestId) return
    ensureMapInstance(point)
    await selectPoint(point, true)
  } catch (error) {
    if (requestId !== mapRequestId) return
    errorText.value = error instanceof Error ? error.message : '地图选择器初始化失败'
    if (!currentPoint.value) {
      currentPoint.value = { longitude: defaultMapLongitude, latitude: defaultMapLatitude }
    }
  } finally {
    if (requestId === mapRequestId) loading.value = false
  }
}

function cleanupMap() {
  mapRequestId += 1
  selectionRequestId += 1
  nearbySearchRequestId += 1
  if (mapInstance) {
    mapInstance.destroy()
    mapInstance = null
    marker = null
  }
}

watch(
  () => props.modelValue,
  (next) => {
    if (next) {
      void initializeMap(true)
    } else {
      cleanupMap()
    }
  },
)
</script>

<template>
  <el-dialog v-model="visible" :title="title || '地图选择地址'" width="880px" destroy-on-close class="amap-picker-dialog">
    <el-alert
      v-if="!hasAmapKey"
      title="未配置高德 Key，无法使用地图选择器。仍可在输入框中手动填写地址。"
      type="warning"
      :closable="false"
      show-icon
    />
    <div v-else class="amap-picker-layout" v-loading="loading">
      <div class="amap-picker-map" ref="mapEl" />
      <aside class="amap-picker-side">
        <el-input v-model="keyword" placeholder="搜索附近地图地点" clearable @keyup.enter="searchNearby()">
          <template #append>
            <el-button :icon="Search" @click="searchNearby()" />
          </template>
        </el-input>
        <div v-if="selected" class="amap-picked-card">
          <span>当前选择</span>
          <strong>{{ selected.address }}</strong>
          <small v-if="formatPointCoordinate({ longitude: selected.longitude, latitude: selected.latitude })">
            {{ formatPointCoordinate({ longitude: selected.longitude, latitude: selected.latitude }) }}
          </small>
        </div>
        <div class="amap-poi-list">
          <button
            v-for="item in poiOptions"
            :key="item.id"
            type="button"
            class="amap-poi-item"
            :class="{ 'is-active': selected?.address === item.address }"
            @click="choosePoi(item)"
          >
            <el-icon><Location /></el-icon>
            <span>
              <strong>{{ item.label }}</strong>
              <small v-if="formatDistanceLabel(item.distance)" class="amap-poi-distance">
                距离当前选点 {{ formatDistanceLabel(item.distance) }}
              </small>
              <small v-if="item.subtitle || item.address">{{ item.subtitle || item.address }}</small>
              <small v-if="formatPointCoordinate({ longitude: item.longitude, latitude: item.latitude })">
                {{ formatPointCoordinate({ longitude: item.longitude, latitude: item.latitude }) }}
              </small>
            </span>
          </button>
        </div>
      </aside>
    </div>
    <el-alert v-if="errorText" class="drawer-hint" :title="errorText" type="warning" :closable="false" show-icon />
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button v-if="hasAmapKey" :icon="Aim" @click="initializeMap(true)">重新定位</el-button>
      <el-button type="primary" :disabled="!selected" @click="confirmSelection">使用该地址</el-button>
    </template>
  </el-dialog>
</template>
