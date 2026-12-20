<template>
  <view class="home-page">
    <!-- ===== 学生角色 ===== -->
    <template v-if="role==='STUDENT'">
      <view class="top-bar"><text class="city-tag">📍 南昌</text><text class="top-title">跑腿</text><text class="role-pill student">🎓 学生</text></view>
      <view class="brand-banner"><view class="banner-left"><text class="banner-big">随叫随到</text><text class="banner-big">省时省心</text></view><text class="banner-mascot">🐆</text></view>
      <view class="form-card">
        <!-- 两种配送类型：帮个忙 + 1对1急送，各占一半 -->
        <view class="delivery-types two-col">
          <view class="dt-tab" :class="{active:activeDelivery==='help'}" @tap="activeDelivery='help'">
            <text class="dt-icon">🤝</text>
            <view class="dt-info"><text class="dt-label">帮个忙</text><text class="dt-desc">取件送达/代取交件</text></view>
          </view>
          <view class="dt-tab" :class="{active:activeDelivery==='express'}" @tap="activeDelivery='express'">
            <text class="dt-icon">⚡</text>
            <view class="dt-info"><text class="dt-label">1对1急送</text><text class="dt-desc">专属优先配送</text></view>
          </view>
        </view>

        <!-- 帮个忙模式 -->
        <template v-if="activeDelivery==='help'">
          <view class="rider-bar"><text>🛵 附近跑腿员随时接单，取件送件一站搞定</text></view>
          <view class="addr-row" @tap="doMapPick('pickup')">
            <view class="dot pickup">取</view>
            <view class="addr-text" :class="{placeholder:!pickupAddr}">{{pickupAddr||'点击地图选择取件地址'}}</view>
          </view>
          <view class="addr-row" @tap="doMapPick('delivery')">
            <view class="dot delivery">收</view>
            <view class="addr-text" :class="{placeholder:!deliveryAddr}">{{deliveryAddr||'点击地图选择送达地址'}}</view>
          </view>
        </template>

        <!-- 1对1急送模式 -->
        <template v-if="activeDelivery==='express'">
          <view class="urgent-banner"><text>⚡ 1对1专属配送 · 优先接单 · 最快送达</text></view>
          <view class="addr-row" @tap="doMapPick('pickup')">
            <view class="dot pickup">取</view>
            <view class="addr-text" :class="{placeholder:!pickupAddr}">{{pickupAddr||'点击地图选择取件地址'}}</view>
          </view>
          <view class="addr-row" @tap="doMapPick('delivery')">
            <view class="dot delivery">收</view>
            <view class="addr-text" :class="{placeholder:!deliveryAddr}">{{deliveryAddr||'点击地图选择送达地址'}}</view>
          </view>
          <view class="express-features">
            <view class="ef-item"><text>🚀</text><text>优先指派</text></view>
            <view class="ef-item"><text>⏱️</text><text>预计20分钟</text></view>
            <view class="ef-item"><text>🔐</text><text>专属服务</text></view>
          </view>
        </template>

        <!-- 去下单按钮（不再显示预估价格） -->
        <view class="submit-row">
          <view class="submit-btn" @tap="goPublish">去下单</view>
        </view>
        <text class="insurance">🛡️ 购买保价，若发生货损，最高全额赔付</text>
      </view>
    </template>

    <!-- ===== 跑腿员角色 ===== -->
    <template v-if="role==='RUNNER'">
      <view class="top-bar"><text class="top-title">任务大厅</text><text class="role-pill runner">🏃 跑腿员</text></view>
      <view class="stats-row three">
        <view class="stat"><text class="stat-num good">{{creditScore}}</text><text class="stat-lbl">信用分</text></view>
        <view class="stat"><text class="stat-num">{{todayOrders}}</text><text class="stat-lbl">今日接单</text></view>
        <view class="stat"><text class="stat-num warn">{{pendingCount}}</text><text class="stat-lbl">待处理</text></view>
      </view>
      <view class="section-card"><view class="sec-head"><text class="sec-title">待抢任务</text></view>
        <view v-if="pendingTasks.length===0" class="empty-box"><text class="empty-icon">📋</text><text>暂无待抢任务</text></view>
        <view v-for="t in pendingTasks" :key="t.id" class="task-item" :class="{'express-task': isExpressTask(t)}" @tap="goOrderDetail(t.id)">
          <view v-if="isExpressTask(t)" class="express-task-banner">⚡ 1对1急送 · 接单后需专心送达</view>
          <view class="task-line"><text class="task-title">{{t.title}}</text><text v-if="isExpressTask(t)" class="express-pill">急送</text><text class="task-fee">¥{{t.fee}}</text></view>
          <view class="task-addresses">
            <view class="task-addr-row"><text class="task-addr-label">取</text><text class="task-addr-text">{{t.pickupAddress || '暂无取件地址'}}</text></view>
            <view class="task-addr-row"><text class="task-addr-label delivery">收</text><text class="task-addr-text">{{t.deliveryAddress || '暂无送达地址'}}</text></view>
          </view>
          <view class="task-meta"><text>预计耗时 {{estimatedMinutesText(t)}} 分钟</text></view>
          <view v-if="orderEligibilityReason(t)" class="eligibility-reason">{{orderEligibilityReason(t)}}</view>
          <view class="task-foot"><text>{{t.createTime}}</text><text class="grab-btn" :class="{disabled: orderEligibilityReason(t)}" @tap.stop="grabOrder(t.id)">{{orderEligibilityReason(t) ? '不可接' : '抢单'}}</text></view>
        </view>
      </view>
    </template>

    <!-- ===== 管理员角色 ===== -->
    <template v-if="role==='ADMIN'">
      <view class="top-bar"><text class="top-title">运营总览</text><text class="role-pill admin">🔧 管理员</text></view>
      <view class="admin-dashboard">
        <view class="dashboard-hero">
          <view>
            <text class="dashboard-title">平台数据总览</text>
            <text class="dashboard-sub">订单、用户、投诉与履约情况</text>
          </view>
          <view class="dashboard-rate">
            <text class="rate-num">{{adminCompletionRate}}%</text>
            <text class="rate-label">完成率</text>
          </view>
        </view>
        <view class="admin-summary-grid">
          <view class="summary-card primary"><text class="summary-num">{{adminStats.totalOrders}}</text><text class="summary-label">总订单</text></view>
          <view class="summary-card"><text class="summary-num">{{adminStats.todayOrders}}</text><text class="summary-label">今日订单</text></view>
          <view class="summary-card warning"><text class="summary-num">{{adminStats.pendingDisputes}}</text><text class="summary-label">待处理投诉</text></view>
          <view class="summary-card"><text class="summary-num">{{adminStats.totalUsers}}</text><text class="summary-label">平台用户</text></view>
        </view>
        <view class="admin-chart-panel">
          <view class="chart-head">
            <text class="chart-title">订单总体统计图</text>
            <text class="chart-note">实时数据</text>
          </view>
          <view class="chart-total">
            <text class="chart-total-num">{{adminStats.totalOrders}}</text>
            <text class="chart-total-label">累计订单量</text>
          </view>
          <view class="chart-bars">
            <view v-for="item in adminChartItems" :key="item.label" class="chart-row">
              <view class="chart-row-head">
                <text class="chart-label">{{item.label}}</text>
                <text class="chart-value">{{item.value}}</text>
              </view>
              <view class="chart-track">
                <view class="chart-fill" :class="item.className" :style="{width:item.percent+'%'}"></view>
              </view>
            </view>
          </view>
        </view>
        <view class="admin-risk-row">
          <view class="risk-card"><text class="risk-num">{{adminStats.pendingOrders}}</text><text class="risk-label">待接单</text></view>
          <view class="risk-card good"><text class="risk-num">{{adminStats.completedOrders}}</text><text class="risk-label">已完成</text></view>
          <view class="risk-card warn"><text class="risk-num">{{adminStats.timeoutOrders}}</text><text class="risk-label">超时单</text></view>
          <view class="risk-card danger"><text class="risk-num">{{adminStats.pendingDisputes}}</text><text class="risk-label">投诉中</text></view>
        </view>
      </view>
    </template>

    <view class="safe-bottom"></view>
  </view>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { useCurrentUser } from '../../composables/useCurrentUser'
import { fetchOrders, acceptOrder, fetchDashboard, fetchOrderDetail, fetchUser, fetchRunnerOrderEligibility } from '../../api/index'

const { currentUser } = useCurrentUser()
const role = computed(() => currentUser.value?.role || 'STUDENT')
// ---- 学生状态 ----
const pickupAddr = ref('')
const deliveryAddr = ref('')
const pickupPoint = ref<{ latitude: number; longitude: number } | null>(null)
const deliveryPoint = ref<{ latitude: number; longitude: number } | null>(null)
const activeDelivery = ref('help')

/** 获取当前 GPS 定位，优先用实际位置打开地图选址 */
function getCurrentPosition(): Promise<{ latitude: number; longitude: number }> {
  return new Promise((resolve) => {
    uni.getLocation({
      type: 'gcj02',
      success: (res) => {
        const lat = Number(res.latitude || 0)
        const lng = Number(res.longitude || 0)
        resolve(lat && lng ? { latitude: lat, longitude: lng } : { latitude: 28.7465, longitude: 115.8602 })
      },
      fail: () => resolve({ latitude: 28.7465, longitude: 115.8602 }),
    })
  })
}

/** 直接打开微信地图选址，不传坐标让微信自动定位用户实际位置 */
function doMapPick(target: 'pickup' | 'delivery') {
  uni.chooseLocation({
    success: (res) => {
      const address = [res.name, res.address].filter(Boolean).join(' ').trim()
      if (!address) {
        uni.showToast({ title: '未获取到地址', icon: 'none' })
        return
      }
      const point = { latitude: Number(res.latitude || 0), longitude: Number(res.longitude || 0) }
      if (target === 'pickup') {
        pickupAddr.value = address
        pickupPoint.value = point.latitude && point.longitude ? point : null
      } else {
        deliveryAddr.value = address
        deliveryPoint.value = point.latitude && point.longitude ? point : null
      }
      uni.showToast({ title: '选址成功', icon: 'success' })
    },
    fail: (err: any) => {
      if (String(err?.errMsg || '').includes('cancel')) return
      uni.showToast({ title: '地图选址失败，请检查定位权限', icon: 'none' })
    },
  })
}

/** 跳转到对应发布页面 */
function goPublish() {
  if (!pickupAddr.value) { uni.showToast({ title: '请选择取件地址', icon: 'none' }); return }
  if (!deliveryAddr.value) { uni.showToast({ title: '请选择收件地址', icon: 'none' }); return }
  const pickup = encodeURIComponent(pickupAddr.value)
  const delivery = encodeURIComponent(deliveryAddr.value)
  const pickupCoord = pickupPoint.value ? `&pickupLat=${pickupPoint.value.latitude}&pickupLng=${pickupPoint.value.longitude}` : ''
  const deliveryCoord = deliveryPoint.value ? `&deliveryLat=${deliveryPoint.value.latitude}&deliveryLng=${deliveryPoint.value.longitude}` : ''
  // 帮个忙 → publish-send, 1对1急送 → publish-express
  const publishPage = activeDelivery.value === 'express' ? '/pages/publish-express/index' : '/pages/publish-send/index'
  const url = publishPage + '?delivery=' + activeDelivery.value + '&pickup=' + pickup + '&to=' + delivery + pickupCoord + deliveryCoord
  uni.navigateTo({ url })
}

// ---- 跑腿员 & 管理员共享逻辑 ----
const tabBarPages = ['/pages/index/index', '/pages/my-orders/index', '/pages/profile/index']
function goMyOrders() { uni.setStorageSync('myOrdersMode', 'running'); uni.switchTab({ url: '/pages/my-orders/index' }) }
function goOrderDetail(id: number) { uni.navigateTo({ url: '/pages/order-detail/index?id=' + id }) }

const creditScore = ref(Number(currentUser.value?.creditScore ?? 100))
const walletBalance = ref(formatMoney(currentUser.value?.walletBalance))
const todayOrders = ref(0)
const pendingCount = ref(0)
const pendingTasks = ref<any[]>([])
const myTasks = ref<any[]>([])
const runnerOrderEligibilityMap = ref<Record<number, any>>({})
const activeRunnerStatuses = ['ACCEPTED', 'PICKED_UP', 'DELIVERED', 'DISPUTED']

function formatMoney(value: any) {
  return Number(value || 0).toFixed(2)
}

function currentRunnerId() {
  if (currentUser.value?.id) return currentUser.value.id
  try {
    const cached = uni.getStorageSync('currentUser')
    return cached ? (JSON.parse(cached)?.id || 0) : 0
  } catch (e) {
    return 0
  }
}

function applyUserStats(user: any) {
  if (!user) return
  creditScore.value = Number(user.creditScore ?? 0)
  walletBalance.value = formatMoney(user.walletBalance)
  const merged = { ...(currentUser.value || {}), ...user, token: currentUser.value?.token || user.token }
  currentUser.value = merged as any
  uni.setStorageSync('currentUser', JSON.stringify(merged))
}

async function refreshCurrentUserStats(runnerId: number) {
  if (!runnerId) {
    applyUserStats(currentUser.value)
    return
  }
  try {
    applyUserStats(await fetchUser(runnerId))
  } catch (e) {
    applyUserStats(currentUser.value)
  }
}

function cacheAcceptedOrder(order: any) {
  uni.setStorageSync('lastAcceptedOrder', JSON.stringify({ order, expiresAt: Date.now() + 30000 }))
}

function mergeCachedOrderUpdate(list: any[]) {
  const raw = uni.getStorageSync('lastOrderUpdate')
  if (!raw) return list
  try {
    const cached = JSON.parse(raw)
    const updated = cached?.order
    if (!updated || Date.now() > cached.expiresAt) return list
    return list.map((o: any) => o.id === updated.id ? { ...o, ...updated } : o)
  } catch (e) {
    return list
  }
}

async function syncOrderDetails(list: any[]) {
  const details = await Promise.all(list.filter((o: any) => activeRunnerStatuses.includes(o.status)).slice(0, 20).map(async (o: any) => { try { return await fetchOrderDetail(o.id) } catch (e) { return null } }))
  const detailMap = new Map<number, any>()
  details.forEach((o: any) => { if (o) detailMap.set(o.id, o) })
  return list.map((o: any) => detailMap.has(o.id) ? { ...o, ...detailMap.get(o.id) } : o)
}

function estimatedMinutesText(task: any) {
  const minutes = Number(task?.estimatedMinutes || 0)
  return minutes >= 5 ? minutes : 30
}

function orderEligibilityReason(task: any) {
  const eligibility = runnerOrderEligibilityMap.value[Number(task?.id)]
  return eligibility && !eligibility.eligible ? (eligibility.reason || '当前不可接单') : ''
}

function getRunnerLocation(): Promise<{ latitude: number; longitude: number } | null> {
  return new Promise((resolve) => {
    uni.getLocation({
      type: 'gcj02',
      success: (res) => {
        const latitude = Number(res.latitude || 0)
        const longitude = Number(res.longitude || 0)
        resolve(latitude && longitude ? { latitude, longitude } : null)
      },
      fail: () => resolve(null),
    })
  })
}

async function loadRunnerData(keepOrder?: any) {
  try {
    const runnerId = currentRunnerId()
    await refreshCurrentUserStats(runnerId)
    const tasks: any = await fetchOrders({ status: 'PENDING', page: 1, size: 100 })
    pendingTasks.value = ((tasks && tasks.records) ? tasks.records : []).filter((t: any) => t.id !== keepOrder?.id)
    pendingCount.value = pendingTasks.value.length
    if (!runnerId) return
    const my: any = await fetchOrders({ runnerId, page: 1, size: 100 })
    myTasks.value = mergeCachedOrderUpdate(((my && my.records) ? my.records : []).filter((o: any) => activeRunnerStatuses.includes(o.status)))
    if (keepOrder && !myTasks.value.some((t: any) => t.id === keepOrder.id)) myTasks.value.unshift(keepOrder)
    myTasks.value = mergeCachedOrderUpdate(await syncOrderDetails(myTasks.value))
    todayOrders.value = myTasks.value.length
  } catch (e) { /* ignore */ }
}

async function grabOrder(id: number) {
  try {
    const uid = currentRunnerId()
    if (!uid) { uni.showToast({ title: '请先登录', icon: 'none' }); return }
    const original = pendingTasks.value.find((t: any) => t.id === id)
    const location = await getRunnerLocation()
    if (!location) { uni.showToast({ title: '请开启定位后再抢单', icon: 'none' }); return }
    const eligibility = await fetchRunnerOrderEligibility(id, location)
    runnerOrderEligibilityMap.value = { ...runnerOrderEligibilityMap.value, [id]: eligibility }
    if (!eligibility.eligible) {
      uni.showToast({ title: eligibility.reason || '当前不可接单', icon: 'none' })
      return
    }
    const accepted: any = await acceptOrder(id, uid, location)
    const acceptedTask = { ...(original || {}), ...(accepted || {}), id, runnerId: uid, status: (accepted && accepted.status) || 'ACCEPTED' }
    pendingTasks.value = pendingTasks.value.filter((t: any) => t.id !== id)
    pendingCount.value = pendingTasks.value.length
    if (!myTasks.value.some((t: any) => t.id === id)) myTasks.value.unshift(acceptedTask)
    todayOrders.value = myTasks.value.length
    uni.setStorageSync('myOrdersMode', 'running')
    cacheAcceptedOrder(acceptedTask)
    uni.showToast({ title: '抢单成功', icon: 'success' })
    loadRunnerData(acceptedTask)
  } catch (e: any) {
    uni.showToast({ title: e.message || '抢单失败', icon: 'error' })
  }
}

// ---- 管理员 ----
const adminStats = ref({ totalOrders: 0, todayOrders: 0, pendingDisputes: 0, totalUsers: 0, pendingOrders: 0, completedOrders: 0, timeoutOrders: 0 })
const adminRecentOrders = ref<any[]>([])
const adminCompletionRate = computed(() => {
  const total = adminStats.value.totalOrders || 0
  if (!total) return 0
  return Math.round((adminStats.value.completedOrders || 0) * 100 / total)
})
const adminChartItems = computed(() => {
  const items = [
    { label: '已完成', value: adminStats.value.completedOrders || 0, className: 'good' },
    { label: '待接单', value: adminStats.value.pendingOrders || 0, className: 'primary' },
    { label: '超时单', value: adminStats.value.timeoutOrders || 0, className: 'warn' },
    { label: '投诉中', value: adminStats.value.pendingDisputes || 0, className: 'danger' },
  ]
  const max = Math.max(...items.map((item) => item.value), 1)
  return items.map((item) => ({ ...item, percent: Math.max(8, Math.round(item.value * 100 / max)) }))
})
async function loadAdminData() { try { const stats: any = await fetchDashboard(); if (stats) adminStats.value = { totalOrders: stats.orderCount || 0, todayOrders: stats.todayOrderCount || stats.pendingOrderCount || 0, pendingDisputes: stats.disputeCount || 0, totalUsers: stats.userCount || 0, pendingOrders: stats.pendingOrderCount || 0, completedOrders: stats.completedOrderCount || 0, timeoutOrders: stats.timeoutOrderCount || 0 }; const orders: any = await fetchOrders({ page: 1, size: 5 }); adminRecentOrders.value = mergeCachedOrderUpdate(await syncOrderDetails((orders && orders.records) ? orders.records : [])) } catch (e) { } }
function statusLabel(status: string) { const map: Record<string, string> = { PENDING: '待接单', ACCEPTED: '已接单', PICKED_UP: '已取件', DELIVERED: '已送达', COMPLETED: '已完成', CANCELED: '已取消', DISPUTED: '投诉中', DISPUTE_RESOLVED: '已解决' }; return map[status] || status }
function statusClass(status: string) { const map: Record<string, string> = { PENDING: 's-warning', ACCEPTED: 's-primary', PICKED_UP: 's-primary', DELIVERED: 's-success', COMPLETED: 's-success', CANCELED: 's-info', DISPUTED: 's-danger', DISPUTE_RESOLVED: 's-danger' }; return map[status] || 's-info' }
function isExpressTask(task: any) { return task?.type === 'EXPRESS' || task?.isUrgent === 1 }

function refreshRoleData() {
  if (role.value === 'RUNNER') loadRunnerData()
  if (role.value === 'ADMIN') loadAdminData()
}

/** 根据角色动态设置底部导航栏第一个 tab 的文字 */
function syncTabBarText() {
  const tabText: Record<string, string> = {
    STUDENT: '下单',
    RUNNER: '接单',
    ADMIN: '数据',
  }
  const text = tabText[role.value] || '下单'
  uni.setTabBarItem({ index: 0, text })
}

onMounted(() => { refreshRoleData(); syncTabBarText() })
onShow(() => { refreshRoleData(); syncTabBarText() })
watch(role, (r) => { if (r === 'RUNNER') loadRunnerData(); if (r === 'ADMIN') loadAdminData(); syncTabBarText() })
</script>

<style scoped>
.home-page{background:#F5F5F5;min-height:100vh}
.top-bar{display:flex;align-items:center;padding:20rpx 30rpx;background:#FFF;gap:16rpx}
.city-tag{font-size:24rpx;color:#666}.top-title{flex:1;font-size:34rpx;font-weight:700;text-align:center}
.role-pill{font-size:22rpx;padding:6rpx 18rpx;border-radius:20rpx}
.role-pill.student{background:#FFF8E1;color:#FF9500}
.role-pill.runner{background:#E8F5E9;color:#34C759}
.role-pill.admin{background:#E3F2FD;color:#1976D2}
.brand-banner{display:flex;justify-content:space-between;align-items:center;padding:56rpx 36rpx;background:linear-gradient(135deg,#FFC300,#FFB000);margin:0 24rpx 24rpx;border-radius:28rpx}
.banner-left{display:flex;flex-direction:column;gap:10rpx}.banner-big{font-size:56rpx;font-weight:900;color:#333}
.banner-mascot{font-size:100rpx}
.form-card{margin:0 24rpx 24rpx;background:#FFF;border-radius:28rpx;padding:32rpx 32rpx}

/* 两列配送类型 */
.delivery-types{display:flex;gap:20rpx;margin-bottom:32rpx}
.delivery-types.two-col .dt-tab{flex:1}
.dt-tab{display:flex;align-items:center;justify-content:center;gap:16rpx;padding:32rpx 28rpx;background:#F8F8F8;border-radius:20rpx;border:3rpx solid transparent}
.dt-tab.active{background:#FFF8E1;border-color:#FFC300}
.dt-icon{font-size:44rpx}.dt-info{display:flex;flex-direction:column;align-items:center}
.dt-label{font-size:30rpx;color:#333;font-weight:700}.dt-desc{font-size:22rpx;color:#999;margin-top:6rpx}
.rider-bar{display:flex;align-items:center;gap:12rpx;padding:24rpx 24rpx;background:#F8F8F8;border-radius:16rpx;margin-bottom:24rpx;font-size:28rpx;color:#666}
.addr-row{display:flex;align-items:center;padding:28rpx 0;border-bottom:1rpx solid #F0F0F0;gap:20rpx}
.dot{width:56rpx;height:56rpx;border-radius:28rpx;display:flex;align-items:center;justify-content:center;font-size:26rpx;font-weight:700;color:#FFF;flex-shrink:0}
.dot.pickup{background:#333}.dot.delivery{background:#FFC300;color:#333}
.addr-text{flex:1;font-size:32rpx;color:#333}.addr-text.placeholder{color:#CCC;font-size:28rpx}
/* 去下单按钮行 */
.submit-row{display:flex;align-items:center;justify-content:center;padding:36rpx 0 16rpx}
.submit-btn{padding:26rpx 100rpx;background:linear-gradient(135deg,#FFC300,#FFB000);border-radius:48rpx;font-size:34rpx;font-weight:700;color:#333}
.insurance{padding:18rpx 0 0;font-size:24rpx;color:#999;text-align:center;display:block}
.urgent-banner{background:linear-gradient(135deg,#FF6B6B,#FF4444);border-radius:18rpx;padding:22rpx 24rpx;margin-bottom:20rpx;text-align:center}
.urgent-banner text{color:#FFF;font-size:28rpx;font-weight:700}
.express-features{display:flex;justify-content:space-around;padding:28rpx 0;margin-top:14rpx;border-top:1rpx solid #F0F0F0}
.ef-item{display:flex;align-items:center;gap:8rpx;font-size:26rpx;color:#666}

/* 跑腿员样式 */
.stats-row{display:grid;grid-template-columns:repeat(4,1fr);gap:12rpx;margin:0 24rpx 20rpx}
.stats-row.four{grid-template-columns:repeat(4,1fr)}
.stats-row.three{grid-template-columns:repeat(3,1fr)}
.stat{background:#FFF;border-radius:18rpx;padding:20rpx 8rpx;text-align:center}
.stat-num{display:block;font-size:36rpx;font-weight:800;color:#333}
.stat-num.warn{color:#FF9500}.stat-num.danger{color:#FF6B6B}.stat-num.good{color:#34C759}.stat-num.bad{color:#FF6B6B}
.stat-lbl{display:block;font-size:20rpx;color:#999;margin-top:4rpx}
.section-card{margin:0 24rpx 20rpx;padding:28rpx;background:#FFF;border-radius:24rpx}
.sec-head{display:flex;justify-content:space-between;align-items:center;margin-bottom:20rpx}
.sec-title{font-size:30rpx;font-weight:700;color:#333}.sec-more{font-size:24rpx;color:#999}
.empty-box{display:flex;flex-direction:column;align-items:center;padding:40rpx 0;color:#999;font-size:24rpx}
.empty-icon{font-size:60rpx;margin-bottom:10rpx}
.task-item{padding:20rpx 0;border-bottom:1rpx solid #F5F5F5}.task-item:last-child{border-bottom:none}
.task-item.express-task{margin:12rpx -8rpx 18rpx;padding:20rpx 18rpx;border:3rpx solid #FF2D55;border-radius:18rpx;background:#FFF7F8;box-shadow:0 10rpx 26rpx rgba(255,45,85,.12)}
.express-task-banner{margin-bottom:14rpx;padding:12rpx 16rpx;border-radius:14rpx;background:linear-gradient(135deg,#FF2D55,#FF7A00);color:#FFF;font-size:23rpx;font-weight:800}
.express-pill{margin:0 12rpx;padding:5rpx 12rpx;border-radius:10rpx;background:#FF2D55;color:#FFF;font-size:21rpx;font-weight:800;flex-shrink:0}
.task-line{display:flex;justify-content:space-between;align-items:center}
.task-title{font-size:28rpx;font-weight:600;color:#333;flex:1}
.task-fee{font-size:32rpx;font-weight:800;color:#FF9500}
.task-addresses{display:flex;flex-direction:column;gap:6rpx;margin-top:10rpx}
.task-meta{margin-top:8rpx;font-size:22rpx;color:#666}
.task-addr-row{display:flex;align-items:flex-start;gap:10rpx;min-width:0}
.task-addr-label{width:32rpx;height:32rpx;border-radius:16rpx;background:#333;color:#FFF;font-size:20rpx;font-weight:700;display:flex;align-items:center;justify-content:center;flex-shrink:0}
.task-addr-label.delivery{background:#FFC300;color:#333}
.task-addr-text{flex:1;min-width:0;font-size:24rpx;color:#666;line-height:34rpx;word-break:break-all;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.task-foot{display:flex;justify-content:space-between;margin-top:8rpx;font-size:22rpx;color:#999}
.grab-btn{padding:4rpx 20rpx;background:#FFC300;color:#333;border-radius:16rpx;font-weight:600}
.grab-btn.disabled{background:#E5E5E5;color:#999}
.eligibility-reason{margin-top:8rpx;padding:8rpx 12rpx;border-radius:10rpx;background:#FFF1F0;color:#FF3B30;font-size:22rpx;line-height:32rpx}
.task-status{font-size:22rpx;padding:4rpx 12rpx;border-radius:8rpx;color:#FFF}
.s-warning{background:#FF9500}.s-primary{background:#FFC300;color:#333}.s-success{background:#34C759}.s-info{background:#999}.s-danger{background:#FF6B6B}

/* 管理员样式 */
.admin-dashboard{padding:0 24rpx 24rpx}
.dashboard-hero{display:flex;align-items:center;justify-content:space-between;padding:42rpx 34rpx;background:linear-gradient(135deg,#172554,#2563EB);border-radius:28rpx;color:#FFF;margin-bottom:20rpx}
.dashboard-title{display:block;font-size:44rpx;font-weight:900;color:#FFF}
.dashboard-sub{display:block;font-size:24rpx;color:rgba(255,255,255,.78);margin-top:10rpx}
.dashboard-rate{width:150rpx;height:150rpx;border-radius:75rpx;background:rgba(255,255,255,.16);display:flex;flex-direction:column;align-items:center;justify-content:center;border:2rpx solid rgba(255,255,255,.3)}
.rate-num{font-size:40rpx;font-weight:900;color:#FFF}.rate-label{font-size:22rpx;color:rgba(255,255,255,.78);margin-top:4rpx}
.admin-summary-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:16rpx;margin-bottom:20rpx}
.summary-card{background:#FFF;border-radius:22rpx;padding:28rpx 24rpx;min-height:132rpx;box-sizing:border-box}
.summary-card.primary{background:#FFF8E1}.summary-card.warning{background:#FFF1F0}
.summary-num{display:block;font-size:46rpx;font-weight:900;color:#222}.summary-label{display:block;font-size:24rpx;color:#777;margin-top:10rpx}
.admin-chart-panel{background:#FFF;border-radius:28rpx;padding:34rpx 30rpx;margin-bottom:20rpx;min-height:560rpx;box-sizing:border-box}
.chart-head{display:flex;align-items:center;justify-content:space-between;margin-bottom:28rpx}
.chart-title{font-size:34rpx;font-weight:900;color:#222}.chart-note{font-size:24rpx;color:#999}
.chart-total{height:170rpx;border-radius:24rpx;background:#F6F8FB;display:flex;flex-direction:column;align-items:center;justify-content:center;margin-bottom:34rpx}
.chart-total-num{font-size:72rpx;font-weight:900;color:#111}.chart-total-label{font-size:24rpx;color:#888;margin-top:4rpx}
.chart-bars{display:flex;flex-direction:column;gap:28rpx}
.chart-row-head{display:flex;align-items:center;justify-content:space-between;margin-bottom:12rpx}
.chart-label{font-size:26rpx;color:#333;font-weight:700}.chart-value{font-size:28rpx;color:#111;font-weight:800}
.chart-track{height:28rpx;background:#EEF1F5;border-radius:16rpx;overflow:hidden}
.chart-fill{height:100%;border-radius:16rpx;background:#2563EB}
.chart-fill.good{background:#34C759}.chart-fill.primary{background:#2563EB}.chart-fill.warn{background:#FF9500}.chart-fill.danger{background:#FF6B6B}
.admin-risk-row{display:grid;grid-template-columns:repeat(4,1fr);gap:12rpx}
.risk-card{background:#FFF;border-radius:18rpx;padding:22rpx 8rpx;text-align:center}
.risk-num{display:block;font-size:34rpx;font-weight:900;color:#222}.risk-label{display:block;font-size:20rpx;color:#888;margin-top:8rpx}
.risk-card.good .risk-num{color:#34C759}.risk-card.warn .risk-num{color:#FF9500}.risk-card.danger .risk-num{color:#FF6B6B}
.safe-bottom{height:120rpx}
</style>
