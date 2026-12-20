<script setup lang="ts">
/**
 * 管理员后台视图：把平台概览、投诉处理、公告、用户和操作日志集中在 Tab 中。
 *
 * 统计图表使用 ECharts，只基于父组件已加载的数据渲染；
 * 后台操作统一通过事件交给父层调用管理员接口，保证权限校验仍在后端完成。
 */
import * as echarts from 'echarts'
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { Bell, Search, Tickets } from '@element-plus/icons-vue'
import type {
  Announcement,
  Dashboard,
  DateCountPoint,
  Dispute,
  DisputeDetail,
  ErrandOrder,
  LoginUser,
  NameValuePoint,
  OperationLogItem,
} from '../api/types'
import PageHeader from '../components/common/PageHeader.vue'
import { getAttachmentUrl } from '../api'
import { formatDate, formatMoney, userSummary } from '../utils/format'
import { statusText, statusType } from '../utils/orderStatus'
import { orderTagOptions, taskTypeOptions } from '../utils/constants'

const props = defineProps<{
  dashboard: Dashboard | null
  orders: ErrandOrder[]
  disputes: Dispute[]
  announcements: Announcement[]
  adminUsers: LoginUser[]
  orderTrendStats: DateCountPoint[]
  taskTypeStats: NameValuePoint[]
  orderStatusStats: NameValuePoint[]
  disputeStatusStats: NameValuePoint[]
  adminDisputeFilter: string
  adminUserKeyword: string
  disputeDetailVisible: boolean
  disputeDetailLoading: boolean
  disputeDetail: DisputeDetail | null
  operationLogs: OperationLogItem[]
  operationLogLoading: boolean
  operationLogPage: number
  operationLogSize: number
  operationLogTotal: number
  operationLogAction: string
  operationLogRole: string
  operationLogKeyword: string
  operationLogStartTime: string
  operationLogEndTime: string
}>()

const emit = defineEmits<{
  'update:adminDisputeFilter': [value: string]
  'update:adminUserKeyword': [value: string]
  'update:disputeDetailVisible': [value: boolean]
  openDisputeDetail: [dispute: Dispute]
  openResolve: [dispute: Dispute]
  openAnnouncement: []
  toggleUserStatus: [user: LoginUser]
  saveAdminUser: [user: LoginUser]
  'update:operationLogPage': [value: number]
  'update:operationLogSize': [value: number]
  'update:operationLogAction': [value: string]
  'update:operationLogRole': [value: string]
  'update:operationLogKeyword': [value: string]
  'update:operationLogStartTime': [value: string]
  'update:operationLogEndTime': [value: string]
  searchOperationLogs: []
  openOrderDetail: [order: ErrandOrder]
}>()

const activeTab = ref<'overview' | 'orders' | 'disputes' | 'announcements' | 'users' | 'logs'>('overview')
const timeoutFilter = ref<'ALL' | 'TIMEOUT' | 'NORMAL'>('ALL')
const urgentFilter = ref<'ALL' | 'URGENT' | 'NORMAL'>('ALL')
const tagFilter = ref('')
const orderUserKeyword = ref('')
const disputeKeyword = ref('')
const disputeTimeRange = ref<[string, string] | null>(null)
const userEditorVisible = ref(false)
const userEditorForm = reactive<LoginUser>({
  id: 0,
  username: '',
  nickname: '',
  role: 'STUDENT',
  phone: '',
  studentNo: '',
  walletBalance: 0,
  frozenAmount: 0,
  creditScore: 100,
  status: 'ACTIVE',
})
const trendRef = ref<HTMLDivElement | null>(null)
const typeRef = ref<HTMLDivElement | null>(null)
const statusRef = ref<HTMLDivElement | null>(null)
const disputeRef = ref<HTMLDivElement | null>(null)

let charts: echarts.ECharts[] = []
const handleResize = () => charts.forEach((c) => c.resize())
const taskTypeLabelMap = new Map(taskTypeOptions.map((item) => [item.value, item.label]))

const pendingDisputes = computed(() => props.disputes.filter((item) => item.status === 'PENDING').length)
const localizedTaskTypeStats = computed(() => props.taskTypeStats.map((item) => ({
  ...item,
  name: taskTypeLabelMap.get(item.name) || item.name,
})))
const manageableAdminUsers = computed(() => props.adminUsers.filter((user) => user.role !== 'ADMIN'))
const filteredManageableAdminUsers = computed(() => {
  const keyword = props.adminUserKeyword.trim()
  if (!keyword) return manageableAdminUsers.value
  return manageableAdminUsers.value.filter((user) => [user.nickname, user.username, user.phone, user.studentNo, user.role, user.status]
    .some((text) => String(text || '').includes(keyword)))
})
const isEditingAdmin = computed(() => userEditorForm.role === 'ADMIN')
const isEditingRunner = computed(() => userEditorForm.role === 'RUNNER')
const filteredDisputes = computed(() => {
  const keyword = disputeKeyword.value.trim()
  const [start, end] = disputeTimeRange.value || []
  const startTime = start ? new Date(start).getTime() : 0
  const endTime = end ? new Date(end).getTime() : 0
  return props.disputes.filter((item) => {
    const statusMatch = !props.adminDisputeFilter || item.status === props.adminDisputeFilter
    const text = [
      item.id,
      item.orderId,
      item.initiatorId,
      item.reason,
      item.adminResult,
      item.status,
    ].map((value) => String(value || '')).join(' ')
    const keywordMatch = !keyword || text.includes(keyword)
    const createdAt = item.createTime ? new Date(item.createTime).getTime() : 0
    const timeMatch = (!startTime || createdAt >= startTime) && (!endTime || createdAt <= endTime)
    return statusMatch && keywordMatch && timeMatch
  }).sort((a, b) => a.status === 'PENDING' ? -1 : b.status === 'PENDING' ? 1 : 0)
})
const adminOrderRows = computed(() => {
  const keyword = orderUserKeyword.value.trim()
  const byTimeout = timeoutFilter.value === 'TIMEOUT'
    ? props.orders.filter((o) => o.isTimeout === 1)
    : timeoutFilter.value === 'NORMAL'
      ? props.orders.filter((o) => o.isTimeout !== 1)
      : props.orders
  return byTimeout.filter((o) => {
    const urgentMatch = urgentFilter.value === 'ALL'
      ? true
      : urgentFilter.value === 'URGENT'
        ? o.isUrgent === 1
        : o.isUrgent !== 1
    const tags = (o.tags || '').split(',').map((item) => item.trim()).filter(Boolean)
    const tagMatch = !tagFilter.value || tags.includes(tagFilter.value)
    const userMatch = matchesOrderUser(o, keyword)
    return urgentMatch && tagMatch && userMatch
  })
})

function findAdminUser(id?: number) {
  if (!id) return null
  return props.adminUsers.find((user) => user.id === id) || null
}

function orderUserLabel(id?: number) {
  const user = findAdminUser(id)
  if (!user) return id ? `#${id}` : '未分配'
  return `${user.nickname || user.username || '用户'} #${user.id}`
}

function matchesOrderUser(order: ErrandOrder, keyword: string) {
  if (!keyword) return true
  const requester = findAdminUser(order.requesterId)
  const runner = findAdminUser(order.runnerId)
  const text = [
    order.requesterId,
    order.runnerId,
    requester?.nickname,
    requester?.username,
    requester?.phone,
    requester?.studentNo,
    runner?.nickname,
    runner?.username,
    runner?.phone,
    runner?.studentNo,
  ].map((value) => String(value || '')).join(' ')
  return text.includes(keyword)
}

function disputeStatusType(status: string): 'danger' | 'success' | 'info' | 'warning' {
  if (status === 'PENDING') return 'danger'
  if (status === 'RESOLVED') return 'success'
  if (status === 'REJECTED') return 'info'
  return 'warning'
}

function disputeStatusText(status: string) {
  if (status === 'PENDING') return '待处理'
  if (status === 'RESOLVED') return '已处理'
  if (status === 'REJECTED') return '已驳回'
  return status
}

function roleText(role: string) {
  const map: Record<string, string> = {
    STUDENT: '学生',
    RUNNER: '跑腿员',
    ADMIN: '管理员',
  }
  return map[role] || role
}

function roleTagType(role: string): 'success' | 'warning' | 'info' {
  if (role === 'STUDENT') return 'success'
  if (role === 'RUNNER') return 'warning'
  return 'info'
}

function openUserEditor(user: LoginUser) {
  Object.assign(userEditorForm, {
    id: user.id,
    username: user.username,
    nickname: user.nickname || '',
    role: user.role || 'STUDENT',
    phone: user.phone || '',
    studentNo: user.studentNo || '',
    walletBalance: Number(user.walletBalance || 0),
    frozenAmount: Number(user.frozenAmount || 0),
    creditScore: Number(user.creditScore || 100),
    status: user.status || 'ACTIVE',
  })
  userEditorVisible.value = true
}

function submitUserEditor() {
  emit('saveAdminUser', { ...userEditorForm })
  userEditorVisible.value = false
}

function actionText(action: string) {
  const map: Record<string, string> = {
    LOGIN_SUCCESS: '登录成功',
    ADMIN_USER_STATUS_CHANGE: '启用/禁用用户',
    ADMIN_USER_UPDATE: '修改用户信息',
    STUDENT_CREATE_ORDER: '发布订单',
    RUNNER_ACCEPT_ORDER: '接单',
    RUNNER_PICKUP_ORDER: '标记取件',
    RUNNER_DELIVER_ORDER: '标记送达',
    STUDENT_COMPLETE_ORDER: '确认完成',
    USER_CANCEL_ORDER: '取消订单',
    USER_RECHARGE: '钱包充值',
    USER_WITHDRAW: '跑腿员提现',
    USER_CREATE_DISPUTE: '发起投诉',
    ADMIN_RESOLVE_DISPUTE: '处理投诉',
    SYSTEM_RECOVER_CREDIT_SCORE: '系统恢复信用分',
    SYSTEM_TIMEOUT_CANCEL_ORDER: '系统取消超时单',
    SYSTEM_TIMEOUT_MARK_ORDER: '系统标记超时',
  }
  return map[action] || action
}

function clearCharts() {
  charts.forEach((chart) => chart.dispose())
  charts = []
}

function renderChart(el: HTMLDivElement | null, option: echarts.EChartsOption) {
  if (!el) return
  const chart = echarts.init(el)
  chart.setOption(option)
  charts.push(chart)
}

async function renderAllCharts() {
  if (activeTab.value !== 'overview') return
  await nextTick()
  clearCharts()
  renderChart(trendRef.value, {
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: props.orderTrendStats.map((i) => i.date) },
    yAxis: { type: 'value' },
    series: [{ type: 'line', data: props.orderTrendStats.map((i) => i.count), smooth: true, areaStyle: {} }],
  })
  renderChart(typeRef.value, {
    tooltip: { trigger: 'item' },
    series: [{ type: 'pie', radius: '60%', data: localizedTaskTypeStats.value }],
  })
  renderChart(statusRef.value, {
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: props.orderStatusStats.map((i) => i.name) },
    yAxis: { type: 'value' },
    series: [{ type: 'bar', data: props.orderStatusStats.map((i) => i.value) }],
  })
  renderChart(disputeRef.value, {
    tooltip: { trigger: 'item' },
    series: [{ type: 'pie', radius: ['40%', '70%'], data: props.disputeStatusStats }],
  })
}

onMounted(() => {
  renderAllCharts()
  window.addEventListener('resize', handleResize)
})

watch(
  () => [
    activeTab.value,
    props.orderTrendStats,
    props.taskTypeStats,
    props.orderStatusStats,
    props.disputeStatusStats,
  ],
  () => {
    renderAllCharts()
  },
  { deep: true },
)

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  clearCharts()
})
</script>

<template>
  <section class="panel admin-panel">
    <PageHeader title="管理员后台" description="按模块管理平台数据、投诉、公告和用户。">
      <template #actions>
        <el-tag type="info"><el-icon><Bell /></el-icon> 管理员模式</el-tag>
      </template>
    </PageHeader>

    <el-tabs v-model="activeTab" class="admin-tabs">
      <el-tab-pane label="数据概览" name="overview">
        <div class="stats-grid">
          <div class="stat"><span>用户数</span><strong>{{ dashboard?.userCount ?? '-' }}</strong></div>
          <div class="stat"><span>订单数</span><strong>{{ dashboard?.orderCount ?? '-' }}</strong></div>
          <div class="stat"><span>待接单</span><strong>{{ dashboard?.pendingOrderCount ?? '-' }}</strong></div>
          <div class="stat"><span>已完成</span><strong>{{ dashboard?.completedOrderCount ?? '-' }}</strong></div>
          <div class="stat"><span>待处理投诉</span><strong>{{ dashboard?.disputeCount ?? '-' }}</strong></div>
          <div class="stat"><span>超时订单</span><strong>{{ dashboard?.timeoutOrderCount ?? '-' }}</strong></div>
        </div>
        <div class="section-title-row">
          <h3>运营统计图表</h3>
        </div>
        <div class="admin-chart-grid">
          <section class="admin-chart-card">
            <h4>近 7 天订单趋势</h4>
            <el-empty v-if="!orderTrendStats.length" description="暂无趋势数据" />
            <div v-else ref="trendRef" class="chart-box" />
          </section>
          <section class="admin-chart-card">
            <h4>任务类型占比</h4>
            <el-empty v-if="!taskTypeStats.length" description="暂无类型数据" />
            <div v-else ref="typeRef" class="chart-box" />
          </section>
          <section class="admin-chart-card">
            <h4>订单状态分布</h4>
            <el-empty v-if="!orderStatusStats.length" description="暂无状态数据" />
            <div v-else ref="statusRef" class="chart-box" />
          </section>
          <section class="admin-chart-card">
            <h4>投诉状态统计</h4>
            <el-empty v-if="!disputeStatusStats.length" description="暂无投诉统计" />
            <div v-else ref="disputeRef" class="chart-box" />
          </section>
        </div>
      </el-tab-pane>

      <el-tab-pane label="所有订单" name="orders">
        <div class="section-title-row">
          <h3>所有订单</h3>
          <div style="display: flex; gap: 8px; flex-wrap: wrap;">
            <el-input
              v-model="orderUserKeyword"
              :prefix-icon="Search"
              placeholder="按学生或跑腿员查询"
              clearable
              style="width: 220px"
            />
            <el-select v-model="timeoutFilter" style="width: 160px">
              <el-option label="全部订单" value="ALL" />
              <el-option label="仅超时订单" value="TIMEOUT" />
              <el-option label="非超时订单" value="NORMAL" />
            </el-select>
            <el-select v-model="urgentFilter" style="width: 130px">
              <el-option label="全部" value="ALL" />
              <el-option label="仅加急" value="URGENT" />
              <el-option label="非加急" value="NORMAL" />
            </el-select>
            <el-select v-model="tagFilter" clearable placeholder="按标签筛选" style="width: 160px">
              <el-option v-for="tag in orderTagOptions" :key="tag" :label="tag" :value="tag" />
            </el-select>
          </div>
        </div>
        <el-table :data="adminOrderRows" stripe empty-text="暂无符合条件的订单">
          <el-table-column prop="orderNo" label="订单号" min-width="150" />
          <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
          <el-table-column label="学生" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ orderUserLabel(row.requesterId) }}</template>
          </el-table-column>
          <el-table-column label="跑腿员" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">{{ orderUserLabel(row.runnerId) }}</template>
          </el-table-column>
          <el-table-column label="加急" width="90">
            <template #default="{ row }">
              <el-tag :type="row.isUrgent === 1 ? 'danger' : 'info'">{{ row.isUrgent === 1 ? '是' : '否' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="tags" label="任务标签" min-width="180" show-overflow-tooltip />
          <el-table-column label="状态" width="130">
            <template #default="{ row }">
              <el-tag :type="statusType(row.status, row)">
                {{ statusText(row.status, row) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="超时标记" width="120">
            <template #default="{ row }">
              <el-tag :type="row.isTimeout === 1 ? 'danger' : 'info'">{{ row.isTimeout === 1 ? '已超时' : '正常' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="timeoutReason" label="超时原因" min-width="220" show-overflow-tooltip />
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button size="small" type="primary" plain :icon="Tickets" @click="$emit('openOrderDetail', row)">
                详情
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane name="disputes">
        <template #label>
          <span>投诉处理</span>
        </template>
        <div class="toolbar admin-toolbar">
          <el-select
            :model-value="adminDisputeFilter"
            placeholder="投诉状态"
            clearable
            @update:model-value="$emit('update:adminDisputeFilter', String($event || ''))"
          >
            <el-option label="待处理" value="PENDING" />
            <el-option label="已处理" value="RESOLVED" />
            <el-option label="已驳回" value="REJECTED" />
          </el-select>
          <el-input
            v-model="disputeKeyword"
            :prefix-icon="Search"
            placeholder="搜索订单ID、发起人ID、投诉原因、处理结果"
            clearable
            style="min-width: 280px;"
          />
          <el-date-picker
            v-model="disputeTimeRange"
            type="datetimerange"
            value-format="YYYY-MM-DD HH:mm:ss"
            start-placeholder="投诉开始时间"
            end-placeholder="投诉结束时间"
            style="width: 360px;"
          />
          <el-tag type="danger" effect="dark">待处理 {{ pendingDisputes }}</el-tag>
        </div>
        <el-table :data="filteredDisputes" stripe empty-text="当前没有符合条件的投诉记录">
          <el-table-column prop="orderId" label="订单ID" width="90" />
          <el-table-column prop="initiatorId" label="发起人ID" width="100" />
          <el-table-column prop="reason" label="投诉原因" min-width="240" show-overflow-tooltip />
          <el-table-column label="投诉时间" min-width="170">
            <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="120">
            <template #default="{ row }">
              <el-tag :type="disputeStatusType(row.status)" :effect="row.status === 'PENDING' ? 'dark' : 'light'">
                {{ disputeStatusText(row.status) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="adminResult" label="处理结果" min-width="220" show-overflow-tooltip />
          <el-table-column label="操作" width="190">
            <template #default="{ row }">
              <el-button size="small" @click="$emit('openDisputeDetail', row)">详情</el-button>
              <el-button size="small" type="primary" :disabled="row.status !== 'PENDING'" @click="$emit('openResolve', row)">处理</el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="公告管理" name="announcements">
        <div class="section-title-row">
          <h3>公告列表</h3>
          <el-button type="primary" @click="$emit('openAnnouncement')">发布公告</el-button>
        </div>
        <el-table :data="announcements" stripe empty-text="暂无公告，可立即发布第一条公告">
          <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
          <el-table-column label="内容" min-width="280">
            <template #default="{ row }">
              <span class="admin-announcement-content">{{ row.content }}</span>
            </template>
          </el-table-column>
          <el-table-column label="发布时间" min-width="180">
            <template #default="{ row }">{{ formatDate(row.publishTime) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="用户管理" name="users">
        <div class="toolbar admin-toolbar">
          <el-input
            :model-value="adminUserKeyword"
            :prefix-icon="Search"
            placeholder="搜索昵称、用户名、手机号、角色"
            clearable
            @update:model-value="$emit('update:adminUserKeyword', String($event || ''))"
          />
        </div>
        <el-table :data="filteredManageableAdminUsers" stripe empty-text="暂无用户数据">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="nickname" label="昵称" min-width="120" show-overflow-tooltip />
          <el-table-column prop="username" label="用户名" min-width="120" show-overflow-tooltip />
          <el-table-column prop="studentNo" label="学号" min-width="120" show-overflow-tooltip />
          <el-table-column label="角色" width="110">
            <template #default="{ row }">
              <el-tag :type="roleTagType(row.role)" effect="light">{{ roleText(row.role) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="钱包余额" width="120">
            <template #default="{ row }">{{ formatMoney(row.walletBalance) }}</template>
          </el-table-column>
          <el-table-column label="冻结金额" width="120">
            <template #default="{ row }">{{ row.role === 'RUNNER' ? '不适用' : formatMoney(row.frozenAmount) }}</template>
          </el-table-column>
          <el-table-column label="信用分" width="100">
            <template #default="{ row }">{{ row.role === 'ADMIN' ? '不适用' : row.creditScore }}</template>
          </el-table-column>
          <el-table-column prop="phone" label="手机号" min-width="140" show-overflow-tooltip />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="row.status === 'DISABLED' ? 'danger' : 'success'">{{ row.status === 'DISABLED' ? '禁用' : '正常' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <el-button size="small" @click="openUserEditor(row)">详情/编辑</el-button>
              <el-button size="small" :type="row.status === 'DISABLED' ? 'success' : 'danger'" @click="$emit('toggleUserStatus', row)">
                {{ row.status === 'DISABLED' ? '启用' : '禁用' }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="操作日志" name="logs">
        <div class="toolbar admin-toolbar" style="display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:10px;">
          <el-select :model-value="operationLogAction" placeholder="操作类型" clearable @update:model-value="$emit('update:operationLogAction', String($event || ''))">
            <el-option label="登录成功" value="LOGIN_SUCCESS" />
            <el-option label="发布订单" value="STUDENT_CREATE_ORDER" />
            <el-option label="接单" value="RUNNER_ACCEPT_ORDER" />
            <el-option label="标记取件" value="RUNNER_PICKUP_ORDER" />
            <el-option label="标记送达" value="RUNNER_DELIVER_ORDER" />
            <el-option label="确认完成" value="STUDENT_COMPLETE_ORDER" />
            <el-option label="取消订单" value="USER_CANCEL_ORDER" />
            <el-option label="钱包充值" value="USER_RECHARGE" />
            <el-option label="发起投诉" value="USER_CREATE_DISPUTE" />
            <el-option label="处理投诉" value="ADMIN_RESOLVE_DISPUTE" />
            <el-option label="系统恢复信用分" value="SYSTEM_RECOVER_CREDIT_SCORE" />
            <el-option label="系统取消超时单" value="SYSTEM_TIMEOUT_CANCEL_ORDER" />
            <el-option label="系统标记超时单" value="SYSTEM_TIMEOUT_MARK_ORDER" />
          </el-select>
          <el-select :model-value="operationLogRole" placeholder="角色" clearable @update:model-value="$emit('update:operationLogRole', String($event || ''))">
            <el-option label="学生" value="STUDENT" />
            <el-option label="跑腿员" value="RUNNER" />
            <el-option label="管理员" value="ADMIN" />
            <el-option label="系统" value="SYSTEM" />
          </el-select>
          <el-input :model-value="operationLogKeyword" placeholder="搜索操作人/详情" clearable @update:model-value="$emit('update:operationLogKeyword', String($event || ''))" />
          <el-date-picker :model-value="operationLogStartTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="开始时间" @update:model-value="$emit('update:operationLogStartTime', String($event || ''))" />
          <el-date-picker :model-value="operationLogEndTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="结束时间" @update:model-value="$emit('update:operationLogEndTime', String($event || ''))" />
          <el-button type="primary" @click="$emit('searchOperationLogs')">查询</el-button>
        </div>

        <el-table :data="operationLogs" v-loading="operationLogLoading" stripe empty-text="暂无操作日志">
          <el-table-column prop="operatorUsername" label="操作人" min-width="110" />
          <el-table-column prop="operatorRole" label="角色" width="90" />
          <el-table-column prop="action" label="操作类型" min-width="160">
            <template #default="{ row }">{{ actionText(row.action) }}</template>
          </el-table-column>
          <el-table-column label="目标对象" min-width="120">
            <template #default="{ row }">{{ row.targetType || '-' }}#{{ row.targetId || '-' }}</template>
          </el-table-column>
          <el-table-column prop="detail" label="详情" min-width="260" show-overflow-tooltip />
          <el-table-column prop="ipAddress" label="IP" width="120" />
          <el-table-column prop="createdAt" label="时间" min-width="170">
            <template #default="{ row }">{{ formatDate(row.createdAt) }}</template>
          </el-table-column>
        </el-table>

        <div style="margin-top:12px;display:flex;justify-content:flex-end;">
          <el-pagination
            :current-page="operationLogPage"
            :page-size="operationLogSize"
            :total="operationLogTotal"
            :page-sizes="[10,20,50]"
            layout="total, sizes, prev, pager, next"
            @update:current-page="$emit('update:operationLogPage', $event)"
            @update:page-size="$emit('update:operationLogSize', $event)"
          />
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="userEditorVisible" title="用户详情与编辑" width="640px">
      <el-form label-position="top">
        <div class="admin-user-editor-grid">
          <el-form-item label="用户ID">
            <el-input :model-value="String(userEditorForm.id)" disabled />
          </el-form-item>
          <el-form-item label="用户名">
            <el-input v-model="userEditorForm.username" disabled />
          </el-form-item>
          <el-form-item label="昵称">
            <el-input v-model="userEditorForm.nickname" />
          </el-form-item>
          <el-form-item label="手机号">
            <el-input v-model="userEditorForm.phone" />
          </el-form-item>
          <el-form-item label="学号">
            <el-input v-model="userEditorForm.studentNo" />
          </el-form-item>
          <el-form-item label="角色">
            <el-select v-model="userEditorForm.role">
              <el-option label="学生" value="STUDENT" />
              <el-option label="跑腿员" value="RUNNER" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="userEditorForm.status">
              <el-option label="正常" value="ACTIVE" />
              <el-option label="禁用" value="DISABLED" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="!isEditingAdmin" label="信用分">
            <el-input-number v-model="userEditorForm.creditScore" :min="0" :max="100" style="width: 100%;" />
          </el-form-item>
          <el-form-item v-if="!isEditingAdmin" label="钱包余额">
            <el-input-number v-model="userEditorForm.walletBalance" :min="0" :precision="2" style="width: 100%;" />
          </el-form-item>
          <el-form-item v-if="userEditorForm.role === 'STUDENT'" label="冻结金额">
            <el-input-number v-model="userEditorForm.frozenAmount" :min="0" :precision="2" style="width: 100%;" />
          </el-form-item>
          <el-form-item v-else-if="isEditingRunner" label="冻结金额">
            <el-input model-value="不适用" disabled />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="userEditorVisible = false">取消</el-button>
        <el-button type="primary" @click="submitUserEditor">保存修改</el-button>
      </template>
    </el-dialog>

    <el-dialog
      :model-value="disputeDetailVisible"
      title="投诉订单详情"
      width="720px"
      @update:model-value="$emit('update:disputeDetailVisible', $event)"
    >
      <div v-loading="disputeDetailLoading">
        <template v-if="disputeDetail">
          <el-descriptions :column="2" border>
            <el-descriptions-item label="订单号">{{ disputeDetail.order?.orderNo || '-' }}</el-descriptions-item>
            <el-descriptions-item label="订单状态">
              <el-tag
                v-if="disputeDetail.order"
                :type="statusType(disputeDetail.order.status, disputeDetail.order, { disputesByOrder: { [disputeDetail.order.id]: [disputeDetail.dispute] } })"
              >
                {{ statusText(disputeDetail.order.status, disputeDetail.order, { disputesByOrder: { [disputeDetail.order.id]: [disputeDetail.dispute] } }) }}
              </el-tag>
              <span v-else>-</span>
            </el-descriptions-item>
            <el-descriptions-item label="发布者">{{ userSummary(disputeDetail.requester) }}</el-descriptions-item>
            <el-descriptions-item label="跑腿员">{{ userSummary(disputeDetail.runner) }}</el-descriptions-item>
            <el-descriptions-item label="学生电话">{{ disputeDetail.requester?.phone || '无手机号' }}</el-descriptions-item>
            <el-descriptions-item label="跑腿员电话">{{ disputeDetail.runner?.phone || '无手机号' }}</el-descriptions-item>
            <el-descriptions-item label="取件地点">{{ disputeDetail.order?.pickupAddress || '-' }}</el-descriptions-item>
            <el-descriptions-item label="送达地点">{{ disputeDetail.order?.deliveryAddress || '-' }}</el-descriptions-item>
            <el-descriptions-item label="任务金额">{{ formatMoney(disputeDetail.order?.fee || 0) }}</el-descriptions-item>
            <el-descriptions-item label="任务类型">{{ taskTypeLabelMap.get(disputeDetail.order?.type || '') || disputeDetail.order?.type || '-' }}</el-descriptions-item>
            <el-descriptions-item label="物品说明" :span="2">{{ disputeDetail.order?.itemDesc || '无' }}</el-descriptions-item>
            <el-descriptions-item label="投诉理由" :span="2">{{ disputeDetail.dispute.reason }}</el-descriptions-item>
            <el-descriptions-item label="处理建议" :span="2">{{ disputeDetail.suggestion }}</el-descriptions-item>
            <el-descriptions-item v-if="disputeDetail.attachments?.length" label="图片凭证" :span="2">
              <el-space wrap>
                <el-image
                  v-for="item in disputeDetail.attachments"
                  :key="item.id"
                  :src="getAttachmentUrl(item.fileUrl)"
                  :preview-src-list="disputeDetail.attachments.map(a => getAttachmentUrl(a.fileUrl))"
                  style="width: 100px; height: 100px; border-radius: 8px;"
                  fit="cover"
                />
              </el-space>
            </el-descriptions-item>
            <el-descriptions-item label="处理结果" :span="2">{{ disputeDetail.dispute.adminResult || '暂未处理' }}</el-descriptions-item>
          </el-descriptions>
        </template>
      </div>
      <template #footer>
        <el-button @click="$emit('update:disputeDetailVisible', false)">关闭</el-button>
        <el-button v-if="disputeDetail?.dispute.status === 'PENDING'" type="primary" @click="$emit('openResolve', disputeDetail.dispute)">
          去处理
        </el-button>
      </template>
    </el-dialog>
  </section>
</template>
