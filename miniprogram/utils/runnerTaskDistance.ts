export interface GeoPoint {
  latitude: number
  longitude: number
}

export interface CampusGeoPoint extends GeoPoint {
  name: string
  aliases: string[]
}

export type GeocodeCache = Record<string, GeoPoint>
export type GeocodeLookup = (address: string) => Promise<GeoPoint | null | undefined>

export const campusGeoPoints: CampusGeoPoint[] = [
  { name: '华东交通大学南区', latitude: 28.7446, longitude: 115.8616, aliases: ['华东交通大学南区', '华东交通大学(南区)', '华东交通大学 南区'] },
  { name: '华东交通大学南区第四食堂', latitude: 28.7441, longitude: 115.8622, aliases: ['南区第四食堂', '第四食堂', '第4食堂', '华东交通大学南区第四食堂'] },
  { name: '学生公寓15栋', latitude: 28.7437, longitude: 115.8622, aliases: ['学生公寓15栋', '学生公寓-15栋', '南区学生宿舍15栋', '15栋'] },
  { name: '华东交通大学图书馆', latitude: 28.7465, longitude: 115.8602, aliases: ['华东交通大学图书馆', '图书馆'] },
  { name: '华东交通大学南区体育馆', latitude: 28.7428, longitude: 115.8611, aliases: ['南区体育馆', '体育馆'] },
  { name: '南区学生宿舍1栋', latitude: 28.7439, longitude: 115.8616, aliases: ['南区学生宿舍1栋', '学生宿舍1栋', '1栋'] },
  { name: '南区学生宿舍5栋', latitude: 28.7443, longitude: 115.8624, aliases: ['南区学生宿舍5栋', '学生宿舍5栋', '5栋'] },
  { name: '北区学生宿舍12栋', latitude: 28.7491, longitude: 115.8587, aliases: ['北区学生宿舍12栋', '学生宿舍12栋', '12栋'] },
  { name: '第一教学楼', latitude: 28.7461, longitude: 115.8612, aliases: ['第一教学楼', '一教'] },
  { name: '第二教学楼', latitude: 28.7456, longitude: 115.8624, aliases: ['第二教学楼', '二教'] },
  { name: '学生食堂一楼', latitude: 28.7451, longitude: 115.8612, aliases: ['学生食堂一楼', '一食堂', '第一食堂'] },
  { name: '学生食堂二楼', latitude: 28.7452, longitude: 115.8612, aliases: ['学生食堂二楼', '二食堂', '第二食堂'] },
  { name: '北区快递驿站', latitude: 28.7482, longitude: 115.8593, aliases: ['北区快递驿站', '菜鸟驿站', '北门快递服务中心'] },
  { name: '南区快递柜', latitude: 28.7439, longitude: 115.8620, aliases: ['南区快递柜', '丰巢快递柜'] },
  { name: '竹园3号楼', latitude: 28.7486, longitude: 115.8587, aliases: ['竹园3号楼', '竹园 3 号楼', '竹园三号楼'] },
  { name: '校医院', latitude: 28.7453, longitude: 115.8594, aliases: ['校医院'] },
]

export function validPoint(latitude: unknown, longitude: unknown) {
  const lat = Number(latitude)
  const lng = Number(longitude)
  return Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) > 0 && Math.abs(lng) > 0
}

export function pointDistanceMeters(a: GeoPoint, b: GeoPoint) {
  const lat1 = a.latitude * Math.PI / 180
  const lat2 = b.latitude * Math.PI / 180
  const dLat = lat2 - lat1
  const dLng = (b.longitude - a.longitude) * Math.PI / 180
  const s = Math.sin(dLat / 2) ** 2 + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLng / 2) ** 2
  return Math.round(6371000 * 2 * Math.atan2(Math.sqrt(s), Math.sqrt(1 - s)))
}

function normalizeAddress(value: unknown) {
  return String(value || '').replace(/[^\u4e00-\u9fa5a-zA-Z0-9]/g, '').toLowerCase()
}

export function geocodeCacheKey(address: unknown) {
  return String(address || '').trim()
}

function pointFrom(value: unknown): GeoPoint | null {
  const point = value as GeoPoint | null | undefined
  if (!point || !validPoint(point.latitude, point.longitude)) return null
  return { latitude: Number(point.latitude), longitude: Number(point.longitude) }
}

export function resolveTaskPickupPoint(task: any, cache: GeocodeCache = {}): GeoPoint | null {
  if (validPoint(task?.pickupLatitude, task?.pickupLongitude)) {
    return { latitude: Number(task.pickupLatitude), longitude: Number(task.pickupLongitude) }
  }
  const key = geocodeCacheKey(task?.pickupAddress)
  const cached = pointFrom(cache[key])
  if (cached) return cached

  const text = normalizeAddress(task?.pickupAddress)
  if (!text) return null
  const match = campusGeoPoints.find((point) => {
    if (text.includes(normalizeAddress(point.name))) return true
    return point.aliases.some((alias) => text.includes(normalizeAddress(alias)))
  })
  return match ? { latitude: match.latitude, longitude: match.longitude } : null
}

export function pickupDistance(task: any, runnerLocation: GeoPoint | null, cache: GeocodeCache = {}) {
  if (!runnerLocation) return Number.POSITIVE_INFINITY
  const point = resolveTaskPickupPoint(task, cache)
  if (!point) return Number.POSITIVE_INFINITY
  return pointDistanceMeters(runnerLocation, point)
}

export function taskDistanceText(task: any, runnerLocation: GeoPoint | null, cache: GeocodeCache = {}) {
  const meters = pickupDistance(task, runnerLocation, cache)
  if (!Number.isFinite(meters)) return task?.createTime || ''
  if (meters < 1000) return `距取件点 ${meters}m`
  return `距取件点 ${(meters / 1000).toFixed(1)}km`
}

export function sortPendingTasksByPickupDistance(list: any[], runnerLocation: GeoPoint | null, cache: GeocodeCache = {}) {
  return [...list].sort((a, b) => {
    const da = pickupDistance(a, runnerLocation, cache)
    const db = pickupDistance(b, runnerLocation, cache)
    if (Number.isFinite(da) || Number.isFinite(db)) return da - db
    return String(b?.createTime || '').localeCompare(String(a?.createTime || ''))
  })
}

export async function enrichTasksWithPickupGeocodes(
  list: any[],
  lookup: GeocodeLookup,
  cache: GeocodeCache = {},
  limit = 30,
) {
  const enriched = [...list]
  let requested = 0
  for (let i = 0; i < enriched.length; i += 1) {
    const task = enriched[i]
    if (validPoint(task?.pickupLatitude, task?.pickupLongitude)) continue
    const key = geocodeCacheKey(task?.pickupAddress)
    if (!key) continue
    const cached = pointFrom(cache[key])
    if (cached) {
      enriched[i] = { ...task, pickupLatitude: cached.latitude, pickupLongitude: cached.longitude }
      continue
    }
    if (requested >= limit) continue
    requested += 1
    try {
      const point = pointFrom(await lookup(key))
      if (!point) continue
      cache[key] = point
      enriched[i] = { ...task, pickupLatitude: point.latitude, pickupLongitude: point.longitude }
    } catch (e) {
      // Keep the original task; sorting will fall back to campus matching or create time.
    }
  }
  return enriched
}
