const assert = require('assert')
const fs = require('fs')
const path = require('path')
const ts = require('typescript')

function loadTsModule(relativePath) {
  const file = path.resolve(__dirname, '..', relativePath)
  const source = fs.readFileSync(file, 'utf8')
  const output = ts.transpileModule(source, {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2019 },
  }).outputText
  const module = { exports: {} }
  const localRequire = (id) => {
    if (id.startsWith('.')) return loadTsModule(path.join(path.dirname(relativePath), id))
    return require(id)
  }
  new Function('require', 'module', 'exports', output)(localRequire, module, module.exports)
  return module.exports
}

const {
  enrichTasksWithPickupGeocodes,
  sortPendingTasksByPickupDistance,
  taskDistanceText,
} = loadTsModule('utils/runnerTaskDistance.ts')

async function main() {
  const runnerLocation = { latitude: 28.7465, longitude: 115.8602 }
  const beijingOrder = {
    id: 1,
    title: 'Beijing helper',
    pickupAddress: 'Beijing Fengtai Railway Station',
    pickupLatitude: 39.8509,
    pickupLongitude: 116.3056,
    createTime: '2026-06-12T20:01:50',
  }
  const oldCampusOrder = {
    id: 2,
    title: 'Campus meal',
    pickupAddress: '华东交通大学南区第四食堂 江西省南昌市新建区华东交通大学(南区)',
    pickupLatitude: null,
    pickupLongitude: null,
    createTime: '2026-06-12T11:30:33',
  }

  const sorted = sortPendingTasksByPickupDistance([beijingOrder, oldCampusOrder], runnerLocation)
  assert.strictEqual(sorted[0].id, oldCampusOrder.id, 'campus order with matched address should sort before far Beijing order')
  assert.match(taskDistanceText(oldCampusOrder, runnerLocation), /^距取件点 /, 'matched campus order should show a distance')

  const oldUnknownNanchangOrder = {
    id: 3,
    title: 'Nanchang city order',
    pickupAddress: '南昌市红谷滩区世贸路144号',
    pickupLatitude: null,
    pickupLongitude: null,
    createTime: '2026-06-12T20:02:00',
  }
  const beforeGeocode = sortPendingTasksByPickupDistance([beijingOrder, oldUnknownNanchangOrder], runnerLocation)
  assert.strictEqual(beforeGeocode[0].id, beijingOrder.id, 'without coordinates or a campus match, the finite-distance order sorts first')

  const cache = {}
  const geocoded = await enrichTasksWithPickupGeocodes([beijingOrder, oldUnknownNanchangOrder], async (address) => {
    assert.strictEqual(address, oldUnknownNanchangOrder.pickupAddress)
    return { latitude: 28.6805, longitude: 115.8588 }
  }, cache)
  const afterGeocode = sortPendingTasksByPickupDistance(geocoded, runnerLocation)
  assert.strictEqual(afterGeocode[0].id, oldUnknownNanchangOrder.id, 'geocoded old address should sort by its resolved coordinate')
  assert.ok(cache[oldUnknownNanchangOrder.pickupAddress], 'geocoded coordinate should be cached by address')

  console.log('runner task distance tests passed')
}

main().catch((error) => {
  console.error(error)
  process.exit(1)
})
