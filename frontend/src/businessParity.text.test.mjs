import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const constantsSource = readFileSync(new URL('./utils/constants.ts', import.meta.url), 'utf8')
const routeEstimateSource = readFileSync(new URL('./utils/routeRewardEstimate.ts', import.meta.url), 'utf8')
const appSource = readFileSync(new URL('./App.vue', import.meta.url), 'utf8')
const orderCardSource = readFileSync(new URL('./components/order/OrderCard.vue', import.meta.url), 'utf8')
const orderDetailSource = readFileSync(new URL('./components/order/OrderDetailDrawer.vue', import.meta.url), 'utf8')
const publishOrderSource = readFileSync(new URL('./views/PublishOrderView.vue', import.meta.url), 'utf8')

test('web task type labels follow the miniprogram meaning of EXPRESS and FETCH', () => {
  assert.match(constantsSource, /\{ label: '1对1急送', value: 'EXPRESS' \}/)
  assert.match(constantsSource, /\{ label: '代取快递', value: 'FETCH' \}/)
  assert.doesNotMatch(constantsSource, /\{ label: '快递代取', value: 'EXPRESS' \}/)
  assert.match(orderCardSource, /EXPRESS: '1对1急送'/)
  assert.match(orderCardSource, /FETCH: '代取快递'/)
  assert.match(orderDetailSource, /EXPRESS: '1对1急送'/)
  assert.match(orderDetailSource, /FETCH: '代取快递'/)
})

test('admin lands directly on backend management without the operation overview entry', () => {
  const adminNav = constantsSource.match(/ADMIN: \[[\s\S]*?\n  \],/)?.[0] || ''

  assert.doesNotMatch(adminNav, /平台运营总览/)
  assert.doesNotMatch(adminNav, /index: 'home'/)
  assert.match(constantsSource, /ADMIN: \[[\s\S]*index: 'admin'[\s\S]*label: '后台管理'/)
  assert.match(appSource, /function defaultView\(role: string\) \{[\s\S]*return role === 'ADMIN' \? 'admin' : 'home'/)
  assert.match(appSource, /if \(currentUser\.value\) \{[\s\S]*activeView\.value = defaultView\(currentUser\.value\.role\)[\s\S]*void loadData\(\)/)
})

test('web publish presets mirror miniprogram prices and urgent express semantics', () => {
  assert.match(constantsSource, /name: '代取快递'[\s\S]*type: 'FETCH'[\s\S]*fee: 4[\s\S]*estimatedMinutes: 30[\s\S]*isUrgent: 0/)
  assert.match(constantsSource, /name: '代取快递'[\s\S]*itemDesc: '取件码：\\n手机尾号：'/)
  assert.match(constantsSource, /name: '1对1急送'[\s\S]*type: 'EXPRESS'[\s\S]*fee: 12[\s\S]*estimatedMinutes: 30[\s\S]*isUrgent: 1/)
  assert.match(constantsSource, /name: '帮送'[\s\S]*type: 'SEND'[\s\S]*fee: 5[\s\S]*estimatedMinutes: 30[\s\S]*isUrgent: 0/)
})

test('web route reward estimate keeps miniprogram pricing but adds express base reward', () => {
  assert.doesNotMatch(routeEstimateSource, /baseRewardByType/)
  assert.doesNotMatch(routeEstimateSource, /Math\.max\(\s*safeNumber\(input\.backendBaseReward\)[\s\S]*safeNumber\(input\.backendSuggestedReward\)[\s\S]*\)/)
  assert.doesNotMatch(routeEstimateSource, /Math\.max\(baseReward,\s*baseReward \+/)
  assert.doesNotMatch(routeEstimateSource, /backendSuggestedReward\s*>\s*0\s*\?\s*backendSuggestedReward\s*:\s*localEstimate/)
  assert.match(routeEstimateSource, /const expressBaseReward = 5/)
  assert.match(routeEstimateSource, /taskType === 'EXPRESS' \? expressBaseReward : 0/)
  assert.match(routeEstimateSource, /let suggestedBeforeCap = localEstimate[\s\S]*if \(taskType === 'EXPRESS' && backendSuggestedReward > 0\) \{[\s\S]*suggestedBeforeCap = backendSuggestedReward/)
  assert.doesNotMatch(routeEstimateSource, /基础最低价|最低报酬|系统最低报酬|报酬不能低于/)
})

test('web publish uses system price without manual surcharge wording', () => {
  assert.match(publishOrderSource, /系统定价/)
  assert.match(publishOrderSource, /系统定价将作为本次冻结费用，不支持手动修改/)
  assert.doesNotMatch(publishOrderSource, /feeMin|feeMax/)
  assert.doesNotMatch(publishOrderSource, /可填写更高|最低报酬|跑腿费用需在/)
  assert.doesNotMatch(publishOrderSource, /Math\.max\(12,\s*Number\(props\.orderForm\.fee/)
})

test('web route duration uses navigation minutes plus handling reserve without a 30 minute floor', () => {
  assert.doesNotMatch(routeEstimateSource, /minimumMinutesByType/)
  assert.doesNotMatch(routeEstimateSource, /FETCH:\s*30/)
  assert.doesNotMatch(routeEstimateSource, /SEND:\s*30/)
  assert.doesNotMatch(routeEstimateSource, /EXPRESS:\s*30/)
  assert.match(routeEstimateSource, /Math\.ceil\(routeDuration \+ handlingMinutes\)/)
})

test('web runner accepting order sends current location to backend eligibility and accept APIs', () => {
  assert.doesNotMatch(appSource, /2 公里/)
  assert.match(appSource, /getRunnerCurrentPosition\(true\)/)
  assert.match(appSource, /fetchRunnerOrderEligibility\(order\.id, runnerLocation\)/)
  assert.match(appSource, /acceptOrder\(order\.id, currentUser\.value!\.id, runnerLocation\)/)
})
