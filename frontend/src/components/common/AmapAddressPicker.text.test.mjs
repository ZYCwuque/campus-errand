import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const source = readFileSync(new URL('./AmapAddressPicker.vue', import.meta.url), 'utf8')

test('map picker visible footer text is readable Chinese', () => {
  for (const text of ['取消', '重新定位', '使用该地址']) {
    assert.match(source, new RegExp(`>${text}<`))
  }
})

test('map picker source does not contain mojibake in visible strings', () => {
  assert.doesNotMatch(source, /[锛塦€]/)
})

test('map canvas click selects the clicked address', () => {
  assert.match(source, /mapInstance\.on\('click'/)
  assert.match(source, /selectPoint\(pointOnMap/)
})

test('map label hotspot click selects the exact labeled POI', () => {
  assert.match(source, /isHotspot: true/)
  assert.match(source, /mapInstance\.on\('hotspotclick'/)
  assert.match(source, /selectHotspot/)
  assert.match(source, /getHotspotDetail/)
})

test('clicked map address prefers nearby POI or AOI names over broad formatted address', () => {
  assert.match(source, /new window\.AMap\.Geocoder\(\{ radius: 1000, extensions: 'all' \}\)/)
  assert.match(source, /regeocode\.pois/)
  assert.match(source, /regeocode\.aois/)
})

test('clicked map address searches nearby POIs when reverse geocode is too broad', () => {
  assert.match(source, /function searchPrecisePoiNearPoint/)
  assert.match(source, /clickedPoiKeywords/)
  assert.match(source, /enhancePickedAddress/)
})

test('selected and nearby map addresses display coordinates', () => {
  assert.match(source, /function formatCoordinate/)
  assert.match(source, /function formatPointCoordinate/)
  assert.match(source, /selected\.longitude/)
  assert.match(source, /item\.longitude/)
})

test('nearby map addresses display calculated distance separately from AMap address text', () => {
  assert.match(source, /formatDistanceLabel\(item\.distance\)/)
  assert.match(source, /距离当前选点/)
  assert.match(source, /function cleanAmapRelativeAddress/)
  assert.doesNotMatch(source, /<strong>\{\{ item\.label \}\}<\/strong>[\s\S]*<small>\{\{ item\.subtitle \|\| item\.address \}\}<\/small>/)
})

test('nearby options refresh from the newly selected map point', () => {
  assert.match(source, /currentPoint\.value = point[\s\S]*await searchNearby\(\)/)
})

test('nearby options do not duplicate the current selected point', () => {
  assert.doesNotMatch(source, /当前地图选点/)
  assert.doesNotMatch(source, /buildCurrentPointOption/)
})

test('nearby options use contextual building keywords around selected dorm labels', () => {
  assert.match(source, /function buildContextualPoiKeywords/)
  assert.match(source, /selected\.value/)
  assert.match(source, /栋/)
})

test('nearby options use AMap input tips for exact dormitory building labels', () => {
  assert.match(source, /VITE_AMAP_WEB_SERVICE_KEY/)
  assert.match(source, /assistant\/inputtips/)
  assert.match(source, /function buildDormitoryInputTipKeywords/)
  assert.match(source, /function searchInputTipsNearPoint/)
})

test('nearby options do not filter dormitory buildings by broad dormitory area name', () => {
  assert.match(source, /function getBuildingNumber/)
  assert.doesNotMatch(source, /itemText\.includes\(selectedText\) \|\| selectedText\.includes\(itemText\)/)
})

test('nearby options run POI fallback after filtering leaves too few choices', () => {
  assert.match(source, /function addCandidateItems/)
  assert.match(source, /bestByAddress\.size < nearbyPoiLimit[\s\S]*searchPoisNearPoint/)
})

test('map is not locked to the inaccurate default campus bounds', () => {
  assert.doesNotMatch(source, /setLimitBounds/)
})

test('map initialization guards against stale location results', () => {
  assert.match(source, /mapRequestId/)
  assert.match(source, /requestId !== mapRequestId/)
})
