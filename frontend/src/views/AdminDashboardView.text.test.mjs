import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const source = readFileSync(new URL('./AdminDashboardView.vue', import.meta.url), 'utf8')

test('admin overview keeps operation charts and moves order management to a separate tab', () => {
  assert.match(source, /name="overview"[\s\S]*?运营统计图表/)
  assert.match(source, /name="orders"[\s\S]*?所有订单/)
  const overview = source.match(/<el-tab-pane label="数据概览" name="overview">[\s\S]*?<el-tab-pane/)?.[0] || ''

  assert.doesNotMatch(overview, /所有订单/)
  assert.match(source, /activeTab = ref<'overview' \| 'orders' \| 'disputes'/)
})

test('admin order tab shows all orders and supports filtering by student or runner', () => {
  assert.match(source, /activeTab = ref<'overview' \| 'orders' \| 'disputes'/)
  assert.match(source, /<el-tab-pane label="所有订单" name="orders">/)
  assert.match(source, /const orderUserKeyword = ref\(''\)/)
  assert.match(source, /const adminOrderRows = computed\(\(\) =>/)
  assert.match(source, /const userMatch = matchesOrderUser\(o, keyword\)/)
  assert.match(source, /:data="adminOrderRows"/)
  assert.match(source, /placeholder="按学生或跑腿员查询"/)
  assert.match(source, /<el-option label="全部" value="ALL" \/>/)
  assert.doesNotMatch(source, /全部加急/)
})

test('admin task type chart displays Chinese task type names', () => {
  assert.match(source, /import \{ orderTagOptions, taskTypeOptions \} from '..\/utils\/constants'/)
  assert.match(source, /const taskTypeLabelMap = new Map/)
  assert.match(source, /const localizedTaskTypeStats = computed\(\(\) =>/)
  assert.match(source, /name: taskTypeLabelMap\.get\(item\.name\) \|\| item\.name/)
  assert.match(source, /data: localizedTaskTypeStats\.value/)
  assert.doesNotMatch(source, /data: props\.taskTypeStats \}/)
})

test('admin users tab excludes admin accounts and applies role-specific financial fields', () => {
  assert.match(source, /const manageableAdminUsers = computed\(\(\) =>/)
  assert.match(source, /role !== 'ADMIN'/)
  assert.match(source, /:data="filteredManageableAdminUsers"/)
  assert.match(source, /row\.role === 'RUNNER' \? '不适用' : formatMoney\(row\.frozenAmount\)/)

  const editor = source.match(/<el-dialog v-model="userEditorVisible"[\s\S]*?<\/el-dialog>/)?.[0] || ''
  assert.doesNotMatch(editor, /value="ADMIN"/)
  assert.match(editor, /v-if="!isEditingAdmin"/)
  assert.match(editor, /v-if="userEditorForm\.role === 'STUDENT'"/)
  assert.match(editor, /v-else-if="isEditingRunner"/)
})

test('admin disputes tab keeps historical records and provides query controls', () => {
  assert.match(source, /const disputeKeyword = ref\(''\)/)
  assert.match(source, /const disputeTimeRange = ref/)
  assert.match(source, /filteredDisputes/)
  assert.match(source, /placeholder="搜索订单ID、发起人ID、投诉原因、处理结果"/)
})

test('admin users tab supports full detail viewing and editing', () => {
  assert.match(source, /const userEditorVisible = ref\(false\)/)
  assert.match(source, /function openUserEditor\(user: LoginUser\)/)
  assert.match(source, /saveAdminUser: \[user: LoginUser/)
  assert.match(source, /title="用户详情与编辑"/)
  assert.match(source, /prop="phone" label="手机号"/)
  assert.match(source, /prop="studentNo" label="学号"/)
})
