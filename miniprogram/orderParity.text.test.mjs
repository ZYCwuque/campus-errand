import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { dirname, resolve } from 'node:path'

const rootDir = dirname(fileURLToPath(import.meta.url))

function read(path) {
  return readFileSync(resolve(rootDir, path), 'utf8')
}

const orderDetailSource = read('src/pages/order-detail/index.vue')
const homeSource = read('src/pages/index/index.vue')
const apiSource = read('src/api/index.ts')
const orderStatusSource = read('src/utils/orderStatus.ts')
const publishFetchSource = read('src/pages/publish-fetch/index.vue')
const publishSendSource = read('src/pages/publish-send/index.vue')
const publishExpressSource = read('src/pages/publish-express/index.vue')
const addressesSource = read('pages/addresses/index.vue')
const routeRewardEstimateSource = read('src/utils/routeRewardEstimate.ts')
const envSource = read('.env.example')
const requestSource = read('src/api/request.ts')
const packageSource = read('package.json')
const projectConfigSource = read('project.config.json')
const wxProjectConfigFixSource = read('scripts/fix-wx-project-config.cjs')

test('miniprogram order detail accepts an order only after obtaining runner location', () => {
  assert.match(orderDetailSource, /function getRunnerLocation\(\)/)
  assert.match(orderDetailSource, /const location = await getRunnerLocation\(\)/)
  assert.match(orderDetailSource, /if \(!location\)/)
  assert.match(orderDetailSource, /acceptOrder\(order\.value\.id, userId\.value, location\)/)
})

test('miniprogram uses help-like order status wording and action labels', () => {
  assert.match(orderStatusSource, /export function isHelpLikeOrder/)
  assert.match(orderStatusSource, /\['HELP', 'DOCUMENT', 'QUEUE', 'OTHER'\]/)
  assert.match(orderStatusSource, /PICKED_UP:\s*'进行中'/)
  assert.match(orderStatusSource, /DELIVERED:\s*'服务已完成'/)
  assert.match(orderStatusSource, /任务正在处理，请保持沟通/)
  assert.match(orderDetailSource, /isHelpOrder/)
  assert.match(orderDetailSource, /pickupActionText/)
  assert.match(orderDetailSource, /deliverActionText/)
  assert.match(orderDetailSource, />\{\{ pickupActionText \}\}<\/button>/)
  assert.match(orderDetailSource, />\{\{ deliverActionText \}\}<\/button>/)
})

test('miniprogram order operation APIs provide non-empty default remarks', () => {
  assert.match(apiSource, /remark:\s*'跑腿员接单'/)
  assert.match(apiSource, /pickupOrder\(id: number, operatorId: number, remark = '已取到物品'\)/)
  assert.match(apiSource, /deliverOrder\(id: number, operatorId: number, remark = '已送达目的地'\)/)
  assert.match(apiSource, /remark:\s*'确认完成'/)
})

test('miniprogram requires cancel reason and handles proof rules by order type', () => {
  assert.match(orderDetailSource, /cancelRemark\.value\.trim\(\)/)
  assert.match(orderDetailSource, /请输入取消原因/)
  assert.match(orderDetailSource, /pickupProofType/)
  assert.match(orderDetailSource, /deliverProofType/)
  assert.match(orderDetailSource, /uploadOptionalProof\(pickupProofType\.value/)
  assert.match(orderDetailSource, /uploadOptionalProof\(deliverProofType\.value/)
  assert.match(orderDetailSource, /const pickupProofType = computed\(\(\) => 'PICKUP_PROOF'/)
  assert.match(orderDetailSource, /const deliverProofType = computed\(\(\) => 'DELIVERY_PROOF'/)
  assert.doesNotMatch(orderDetailSource, /请先上传送达凭证/)
})

test('miniprogram task pool checks per-order runner eligibility before accepting', () => {
  assert.match(apiSource, /export function fetchRunnerOrderEligibility/)
  assert.match(apiSource, /\/runners\/me\/orders\/\$\{orderId\}\/eligibility/)
  assert.match(homeSource, /fetchRunnerOrderEligibility/)
  assert.match(homeSource, /runnerOrderEligibilityMap/)
  assert.match(homeSource, /const eligibility = await fetchRunnerOrderEligibility\(id, location\)/)
  assert.match(homeSource, /if \(!eligibility\.eligible\)/)
  assert.match(homeSource, /orderEligibilityReason\(t\)/)
})

test('miniprogram order detail prefers backend Amap bicycling route before local fallback', () => {
  assert.match(orderDetailSource, /fetchBicyclingRoute/)
  assert.match(orderDetailSource, /async function resolveNavigationRoute/)
  assert.match(orderDetailSource, /const route = await fetchBicyclingRoute\(/)
  assert.match(orderDetailSource, /plannedRoute\.value = await resolveNavigationRoute\(/)
  assert.match(orderDetailSource, /return buildCampusRoute\(start, target\)/)
})

test('miniprogram publish pages use backend reward suggestion and dynamic estimated minutes', () => {
  for (const source of [publishFetchSource, publishSendSource, publishExpressSource]) {
    assert.match(source, /fetchRewardSuggestion/)
    assert.match(source, /estimatedMinutes/)
    assert.match(source, /applyRewardSuggestion/)
    assert.match(source, /estimatedMinutes: form\.estimatedMinutes/)
    assert.doesNotMatch(source, /estimatedMinutes:\s*30/)
  }
})

test('miniprogram publish pages share web route reward estimate logic', () => {
  assert.match(routeRewardEstimateSource, /export function calculateRouteRewardEstimate/)
  assert.doesNotMatch(routeRewardEstimateSource, /baseRewardByType/)
  assert.doesNotMatch(routeRewardEstimateSource, /Math\.max\(\s*safeNumber\(input\.backendBaseReward\)[\s\S]*safeNumber\(input\.backendSuggestedReward\)[\s\S]*\)/)
  assert.doesNotMatch(routeRewardEstimateSource, /Math\.max\(baseReward,\s*baseReward \+/)
  assert.doesNotMatch(routeRewardEstimateSource, /backendSuggestedReward\s*>\s*0\s*\?\s*backendSuggestedReward\s*:\s*localEstimate/)
  assert.match(routeRewardEstimateSource, /const expressBaseReward = 5/)
  assert.match(routeRewardEstimateSource, /taskType === 'EXPRESS' \? expressBaseReward : 0/)
  assert.match(routeRewardEstimateSource, /let suggestedBeforeCap = localEstimate[\s\S]*if \(taskType === 'EXPRESS' && backendSuggestedReward > 0\) \{[\s\S]*suggestedBeforeCap = backendSuggestedReward/)
  assert.match(routeRewardEstimateSource, /routeDurationMinutes/)
  assert.match(routeRewardEstimateSource, /routeDistanceMeters/)

  for (const source of [publishFetchSource, publishSendSource, publishExpressSource]) {
    assert.match(source, /calculateRouteRewardEstimate/)
    assert.match(source, /fetchBicyclingRoute/)
    assert.doesNotMatch(source, /function estimateFee/)
    assert.doesNotMatch(source, /function estimateEstimatedMinutes/)
    assert.doesNotMatch(source, /Math\.max\((?:8|10),\s*Math\.ceil\(distance\s*\/\s*(?:70|85)\)\s*\+\s*(?:6|8)\)/)
  }
})

test('miniprogram publish pages show system price without manual surcharge controls', () => {
  for (const source of [publishFetchSource, publishSendSource, publishExpressSource]) {
    assert.match(source, /系统定价/)
    assert.match(source, /不支持手动/)
    assert.doesNotMatch(source, /feeInput|feePresets|validateFee|setFee|fee-presets|fee-tag/)
    assert.doesNotMatch(source, /Math\.max\(MIN_FEE,\s*estimate\.suggestedReward\)/)
    assert.doesNotMatch(source, /form\.fee\s*\|\|\s*(?:MIN_FEE|5|12)/)
    assert.doesNotMatch(source, /form\.fee\s*=\s*0/)
    assert.doesNotMatch(source, /报酬不能低于|可填写更高|手动调整|最低报酬/)
  }
})

test('miniprogram fetch publish page starts with pickup code and phone suffix template', () => {
  assert.match(publishFetchSource, /itemDesc: '取件码：\\n手机尾号：'/)
  assert.match(publishFetchSource, /itemDesc: form\.itemDesc \|\| '取件码：\\n手机尾号：'/)
})

test('miniprogram env example documents required Amap keys', () => {
  assert.match(envSource, /^VITE_AMAP_WEIXIN_KEY=/m)
  assert.match(envSource, /^VITE_AMAP_WEB_SERVICE_KEY=/m)
})

test('miniprogram env example keeps API base urls configurable', () => {
  assert.match(envSource, /^VITE_API_BASE_URL=/m)
  assert.match(envSource, /^VUE_APP_API_BASE_URL=/m)
  assert.doesNotMatch(envSource, /cpolar\.cn/)
  assert.match(requestSource, /手机和电脑是否在同一网络/)
})

test('miniprogram API requests fall back between devtools and phone backend urls', () => {
  assert.match(requestSource, /function getApiBaseUrls\(\)/)
  assert.match(requestSource, /platform === 'devtools'/)
  assert.match(requestSource, /platform === 'windows'/)
  assert.match(requestSource, /http:\/\/127\.0\.0\.1:8080\/api/)
  assert.match(requestSource, /http:\/\/localhost:8080\/api/)
  assert.match(requestSource, /requestWithBaseUrl<T>\(config, baseUrls, index \+ 1\)/)
})

test('miniprogram is configured as a single WeChat mini program build', () => {
  assert.match(packageSource, /"build:mp-weixin"/)
  assert.match(projectConfigSource, /"miniprogramRoot": "dist\/build\/mp-weixin\/"/)
  assert.match(wxProjectConfigFixSource, /buildRootConfigPath/)
  assert.match(wxProjectConfigFixSource, /miniprogramRoot = 'mp-weixin\/'/)
  assert.doesNotMatch(packageSource, /build:(student|runner|admin)/)
  assert.doesNotMatch(packageSource, /postbuild\.cjs/)
})

test('miniprogram location pickers invoke chooseLocation and keep Nanchang campus fallback coordinates', () => {
  assert.match(addressesSource, /const campusMapCenter = \{ latitude: 28\.7465, longitude: 115\.8602 \}/)
  assert.match(addressesSource, /uni\.chooseLocation\(\{[\s\S]*latitude: campusMapCenter\.latitude[\s\S]*longitude: campusMapCenter\.longitude/)
  for (const source of [homeSource, publishFetchSource]) {
    assert.match(source, /latitude:\s*28\.7465,\s*longitude:\s*115\.8602/)
    assert.match(source, /uni\.chooseLocation\(\{/)
  }
  for (const source of [publishSendSource, publishExpressSource]) {
    assert.match(source, /uni\.chooseLocation\(\{/)
  }
})

test('duplicated miniprogram root pages stay in sync with src pages for order flows', () => {
  const pagePaths = [
    'my-orders/index.vue',
    'order-detail/index.vue',
    'publish-fetch/index.vue',
    'publish-send/index.vue',
    'publish-express/index.vue',
  ]

  for (const pagePath of pagePaths) {
    assert.equal(read(`pages/${pagePath}`), read(`src/pages/${pagePath}`), pagePath)
  }
})
