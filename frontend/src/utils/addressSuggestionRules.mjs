export const MAP_SUGGESTION_SOURCES = new Set(['CURRENT', 'NEARBY'])

export function formatDistanceLabel(distance) {
  const value = Number(distance)
  if (!Number.isFinite(value)) return ''
  if (value >= 1000) return `${(value / 1000).toFixed(1)}km`
  return `${Math.round(value)}m`
}

export function withDistanceLabel(name, distance) {
  const distanceText = formatDistanceLabel(distance)
  return distanceText ? `${name} · ${distanceText}` : String(name || '')
}

export function filterMapSuggestions(items) {
  return items.filter((item) => MAP_SUGGESTION_SOURCES.has(item.source))
}

export function sortByNearestDistance(items) {
  return [...items].sort((a, b) => {
    const distanceA = Number.isFinite(Number(a.distance)) ? Number(a.distance) : Number.POSITIVE_INFINITY
    const distanceB = Number.isFinite(Number(b.distance)) ? Number(b.distance) : Number.POSITIVE_INFINITY
    if (distanceA !== distanceB) return distanceA - distanceB
    return String(a.label || '').localeCompare(String(b.label || ''), 'zh-Hans-CN')
  })
}
