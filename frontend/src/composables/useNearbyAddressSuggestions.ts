import { computed, ref, type Ref } from 'vue'
import type { CampusLocation, CommonAddress } from '../api/types'
import {
  filterMapSuggestions,
  sortByNearestDistance,
  withDistanceLabel,
} from '../utils/addressSuggestionRules'

declare global {
  interface Window {
    AMap?: any
    _AMapSecurityConfig?: {
      securityJsCode?: string
    }
    __campusErrandAmapLoader?: Promise<void>
  }
}

export type AddressSuggestionSource = 'CURRENT' | 'NEARBY'

export interface AddressSuggestion {
  value: string
  label: string
  address: string
  source: AddressSuggestionSource
  id?: number
  locationId?: number
  subtitle?: string
  distance?: number
  accuracy?: number
  latitude?: number
  longitude?: number
}

interface LocatedAddress {
  latitude: number
  longitude: number
  accuracy?: number
  formattedAddress: string
  source: 'AMAP' | 'BROWSER'
}

const amapKey = String(import.meta.env.VITE_AMAP_KEY || '').trim()
const amapSecurityCode = String(import.meta.env.VITE_AMAP_SECURITY_CODE || '').trim()
const defaultKeywords = [
  '宿舍',
  '食堂',
  '快递',
  '超市',
  '便利店',
  '教学楼',
  '实验楼',
  '图书馆',
  '校门',
  '操场',
  '体育馆',
  '医务室',
  '医院',
  '奶茶',
  '咖啡',
  '打印',
  '停车场',
]
const searchRadius = Number(import.meta.env.VITE_NEARBY_SEARCH_RADIUS || 900)
const nearbyResultLimit = Number(import.meta.env.VITE_NEARBY_RESULT_LIMIT || 30)

function normalizeAddress(value: string) {
  return value.trim().replace(/\s+/g, ' ')
}

function includesKeyword(value: string, keyword: string) {
  const normalizedKeyword = normalizeAddress(keyword).toLowerCase()
  if (!normalizedKeyword) return true
  return normalizeAddress(value).toLowerCase().includes(normalizedKeyword)
}


function getLngLat(point: any) {
  const longitude = Number(typeof point?.getLng === 'function' ? point.getLng() : point?.lng)
  const latitude = Number(typeof point?.getLat === 'function' ? point.getLat() : point?.lat)
  if (!Number.isFinite(longitude) || !Number.isFinite(latitude)) return undefined
  return { longitude, latitude }
}

function loadAmapScript() {
  if (!amapKey) return Promise.reject(new Error('未配置地图 Key，无法使用高德定位'))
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
    script.onerror = () => reject(new Error('地图脚本加载失败，已切换为校园地点和常用地址'))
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

function reverseGeocode(longitude: number, latitude: number): Promise<string> {
  return new Promise((resolve, reject) => {
    const geocoder = new window.AMap.Geocoder({ radius: 1000, extensions: 'base' })
    geocoder.getAddress([longitude, latitude], (status: string, result: any) => {
      if (status === 'complete' && result?.regeocode) {
        resolve(String(result.regeocode.formattedAddress || ''))
        return
      }
      reject(new Error('高德逆地址解析失败'))
    })
  })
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
    return Promise.reject(new Error('当前浏览器不支持定位，已显示校园地点和常用地址'))
  }
  const isLocalhost = ['localhost', '127.0.0.1'].includes(window.location.hostname)
  if (!window.isSecureContext && !isLocalhost) {
    return Promise.reject(new Error('浏览器定位需要 HTTPS 或 localhost，已显示校园地点和常用地址'))
  }
  return new Promise((resolve, reject) => {
    navigator.geolocation.getCurrentPosition(resolve, (error) => {
      const messageMap: Record<number, string> = {
        1: '你拒绝了浏览器定位，已显示校园地点和常用地址',
        2: '暂时无法获取当前位置，已显示校园地点和常用地址',
        3: '定位超时，已显示校园地点和常用地址',
      }
      reject(new Error(messageMap[error.code] || error.message || '定位失败，已显示校园地点和常用地址'))
    }, {
      enableHighAccuracy: true,
      timeout: 8000,
      maximumAge: 30000,
    })
  })
}

async function locateByAmap(): Promise<LocatedAddress> {
  await ensureAmapPlugins(['AMap.Geolocation', 'AMap.Geocoder'])
  return new Promise((resolve, reject) => {
    const geolocation = new window.AMap.Geolocation({
      enableHighAccuracy: true,
      timeout: 10000,
      convert: true,
      showButton: false,
      showMarker: false,
      showCircle: false,
    })
    geolocation.getCurrentPosition(async (status: string, result: any) => {
      const point = getLngLat(result?.position)
      if (status !== 'complete' || !point) {
        reject(new Error(result?.message || '高德定位失败，已显示校园地点和常用地址'))
        return
      }
      try {
        const formattedAddress = normalizeAddress(String(result.formattedAddress || ''))
          || await reverseGeocode(point.longitude, point.latitude)
        resolve({
          ...point,
          accuracy: Number(result.accuracy || 0),
          formattedAddress,
          source: 'AMAP',
        })
      } catch (error) {
        reject(error)
      }
    })
  })
}

async function locateByBrowserAndAmapRegeo(): Promise<LocatedAddress> {
  await ensureAmapPlugins(['AMap.Geocoder'])
  const position = await getBrowserPosition()
  const converted = await convertGpsToAmap(position.coords.longitude, position.coords.latitude)
  const formattedAddress = await reverseGeocode(converted.longitude, converted.latitude)
  return {
    ...converted,
    accuracy: position.coords.accuracy,
    formattedAddress,
    source: 'BROWSER',
  }
}

export function useNearbyAddressSuggestions(
  _commonAddresses?: Ref<CommonAddress[]>,
  _campusLocations?: Ref<CampusLocation[]>,
) {
  const locating = ref(false)
  const searchingNearby = ref(false)
  const nearbyErrorText = ref('')
  const currentAddress = ref<AddressSuggestion | null>(null)
  const nearbySuggestions = ref<AddressSuggestion[]>([])
  const hasAmapKey = computed(() => Boolean(amapKey))
  let refreshPromise: Promise<void> | undefined

  function buildCurrentSuggestion(query: string) {
    if (!currentAddress.value) return []
    return includesKeyword(`${currentAddress.value.label} ${currentAddress.value.address}`, query)
      ? [currentAddress.value]
      : []
  }


  function dedupeSuggestions(items: AddressSuggestion[]) {
    const seen = new Set<string>()
    return items.filter((item) => {
      const key = normalizeAddress(`${item.source}:${item.address || item.label}`).toLowerCase()
      if (!key || seen.has(key)) return false
      seen.add(key)
      return true
    })
  }

  function dedupeAndSortNearbySuggestions(items: AddressSuggestion[]) {
    const bestByKey = new Map<string, AddressSuggestion>()
    for (const item of items) {
      const key = normalizeAddress(`${item.address || item.label}`).toLowerCase()
      if (!key) continue
      const existing = bestByKey.get(key)
      const currentDistance = Number.isFinite(item.distance) ? Number(item.distance) : Number.POSITIVE_INFINITY
      const existingDistance = existing && Number.isFinite(existing.distance) ? Number(existing.distance) : Number.POSITIVE_INFINITY
      if (!existing || currentDistance < existingDistance) {
        bestByKey.set(key, item)
      }
    }
    return sortByNearestDistance(Array.from(bestByKey.values()))
  }

  async function searchNearby(keyword: string) {
    if (!amapKey || !currentAddress.value?.longitude || !currentAddress.value?.latitude) return []
    await ensureAmapPlugins(['AMap.PlaceSearch'])
    const center = [
      currentAddress.value.longitude,
      currentAddress.value.latitude,
    ]
    const words = normalizeAddress(keyword) ? [keyword] : defaultKeywords
    const groups = await Promise.all(words.map((word) => new Promise<AddressSuggestion[]>((resolve) => {
      const placeSearch = new window.AMap.PlaceSearch({
        pageSize: normalizeAddress(keyword) ? 20 : 25,
        pageIndex: 1,
        extensions: 'base',
      })
      placeSearch.searchNearBy(word, center, searchRadius, (status: string, result: any) => {
        if (status !== 'complete' || !Array.isArray(result?.poiList?.pois)) {
          resolve([])
          return
        }
        resolve(result.poiList.pois.map((poi: any) => {
          const distance = Number(poi.distance)
          const point = getLngLat(poi.location)
          const poiAddress = normalizeAddress(String(poi.address || poi.district || ''))
          return {
            value: `nearby:${poi.id || `${poi.name}-${poi.location}`}`,
            label: withDistanceLabel(String(poi.name || ''), distance),
            address: poiAddress ? `${poi.name}，${poiAddress}` : String(poi.name || ''),
            source: 'NEARBY',
            subtitle: poiAddress || '附近地点',
            distance,
            latitude: point?.latitude,
            longitude: point?.longitude,
          } satisfies AddressSuggestion
        }))
      })
    })))
    return dedupeAndSortNearbySuggestions(groups.flat()).slice(0, nearbyResultLimit)
  }

  async function locateCurrentAddress() {
    if (!hasAmapKey.value) {
      throw new Error('未配置地图 Key，无法获取地图定位地点')
    }
    try {
      return await locateByAmap()
    } catch {
      return locateByBrowserAndAmapRegeo()
    }
  }

  async function refreshNearbyAddresses(force = false) {
    if (refreshPromise && !force) return refreshPromise
    if (!hasAmapKey.value) {
      nearbyErrorText.value = '未配置地图 Key，无法获取地图定位地点'
      currentAddress.value = null
      nearbySuggestions.value = []
      return
    }
    if (currentAddress.value && nearbySuggestions.value.length && !force) return
    refreshPromise = doRefreshNearbyAddresses()
    try {
      await refreshPromise
    } finally {
      refreshPromise = undefined
    }
  }

  async function doRefreshNearbyAddresses() {
    locating.value = true
    nearbyErrorText.value = ''
    try {
      const located = await locateCurrentAddress()
      currentAddress.value = {
        value: 'current:amap',
        label: '当前位置 · 高德定位',
        address: located.formattedAddress,
        source: 'CURRENT',
        subtitle: `${located.source === 'AMAP' ? '高德定位' : '浏览器定位 + 高德解析'}${located.accuracy ? `，精度约 ${Math.round(located.accuracy)}m` : ''}`,
        accuracy: located.accuracy,
        latitude: located.latitude,
        longitude: located.longitude,
      }
      searchingNearby.value = true
      nearbySuggestions.value = await searchNearby('')
    } catch (error) {
      currentAddress.value = null
      nearbySuggestions.value = []
      nearbyErrorText.value = error instanceof Error ? error.message : '附近地图地点获取失败，请重新定位或手动输入'
    } finally {
      locating.value = false
      searchingNearby.value = false
    }
  }

  async function findAddressSuggestions(_mode: 'pickup' | 'delivery' | 'service', query: string) {
    const normalizedQuery = normalizeAddress(query)
    if (hasAmapKey.value && normalizedQuery && !currentAddress.value && !nearbyErrorText.value) {
      await refreshNearbyAddresses()
    }
    const current = buildCurrentSuggestion(query)
    let nearby = nearbySuggestions.value.filter((item) => includesKeyword(`${item.label} ${item.address} ${item.subtitle || ''}`, query))
    if (hasAmapKey.value && normalizedQuery && currentAddress.value) {
      searchingNearby.value = true
      nearbyErrorText.value = ''
      try {
        nearby = await searchNearby(query)
      } catch (error) {
        nearbyErrorText.value = error instanceof Error ? error.message : '附近地图地点搜索失败，请重新定位或手动输入'
      } finally {
        searchingNearby.value = false
      }
    }
    return filterMapSuggestions(dedupeSuggestions([...current, ...nearby])).slice(0, nearbyResultLimit)
  }

  return {
    locating,
    searchingNearby,
    nearbyErrorText,
    currentAddress,
    hasAmapKey,
    findAddressSuggestions,
    refreshNearbyAddresses,
  }
}
