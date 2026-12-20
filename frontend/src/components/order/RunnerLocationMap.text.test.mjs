import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const source = readFileSync(new URL('./RunnerLocationMap.vue', import.meta.url), 'utf8')

test('runner navigation uses saved order coordinates before geocoding addresses', () => {
  assert.match(source, /function buildOrderPointFromCoordinates/)
  assert.match(source, /props\.order\.pickupLatitude/)
  assert.match(source, /props\.order\.pickupLongitude/)
  assert.match(source, /props\.order\.deliveryLatitude/)
  assert.match(source, /props\.order\.deliveryLongitude/)
})

test('runner location refresh does not automatically re-plan an active route', () => {
  const renderAmapBody = source.match(/async function renderAmap\(\) \{[\s\S]*?\n\}/)?.[0] || ''

  assert.doesNotMatch(renderAmapBody, /planRouteInPage/)
})

test('runner location refresh updates markers without clearing route overlays', () => {
  const renderAmapBody = source.match(/async function renderAmap\(\) \{[\s\S]*?\n\}/)?.[0] || ''

  assert.doesNotMatch(renderAmapBody, /clearMap\(/)
  assert.match(source, /function clearMapMarkers\(\)/)
})

test('silent runner location polling does not repeatedly geocode resolved order addresses', () => {
  const loadLocationBody = source.match(/async function loadLocation\(silent = false\) \{[\s\S]*?\n\}/)?.[0] || ''

  assert.match(source, /function shouldResolveOrderPoints\(silent: boolean\)/)
  assert.match(loadLocationBody, /if \(shouldResolveOrderPoints\(silent\)\) \{\s+await geocodeOrderAddresses\(\)\s+\}/)
})

test('runner navigation clears loading when AMap callbacks do not return', () => {
  assert.match(source, /const amapCallbackTimeoutMs/)
  assert.match(source, /window\.setTimeout\(\(\) => \{/)
  assert.match(source, /AMap\.Geocoder 超时/)
  assert.match(source, /AMap\.Riding 超时/)
})
test('preview navigation notice is shown above the map instead of overlaying the map layout', () => {
  const previewNoticeIndex = source.indexOf('class="preview-navigation-hint"')
  const mapShellIndex = source.indexOf('class="runner-map-shell"')

  assert.notEqual(previewNoticeIndex, -1)
  assert.notEqual(mapShellIndex, -1)
  assert.ok(previewNoticeIndex < mapShellIndex)
  assert.doesNotMatch(source, /v-else-if="isPreviewNavigation"\s+class="drawer-hint"/)
})
