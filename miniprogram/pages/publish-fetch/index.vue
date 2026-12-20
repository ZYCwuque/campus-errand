<template>
  <view class="publish-page">
    <view class="mode-header">
      <text class="mode-icon">取</text>
      <view class="mode-info">
        <text class="mode-title">代取快递</text>
        <text class="mode-desc">跑腿员取件后送到指定地点</text>
      </view>
    </view>

    <view class="section">
      <text class="section-title">取送地址</text>
      <view class="addr-card" @tap="openPicker('pickup')">
        <view class="addr-dot pickup">取</view>
        <view class="addr-content">
          <text class="addr-label">取件地址 <text class="required">*</text></text>
          <text class="addr-text" :class="{ placeholder: !form.pickupAddress }">{{ form.pickupAddress || '点击选择取件地址' }}</text>
        </view>
        <text class="addr-arrow">›</text>
      </view>
      <view class="addr-card" @tap="openPicker('delivery')">
        <view class="addr-dot delivery">送</view>
        <view class="addr-content">
          <text class="addr-label">送达地址 <text class="required">*</text></text>
          <text class="addr-text" :class="{ placeholder: !form.deliveryAddress }">{{ form.deliveryAddress || '点击选择送达地址' }}</text>
        </view>
        <text class="addr-arrow">›</text>
      </view>
    </view>

    <view class="section">
      <text class="section-title">物品信息</text>
      <view class="type-grid">
        <view v-for="item in taskTypeOptions" :key="item.value" class="type-chip" :class="{ active: form.type === item.value }" @tap="chooseTaskType(item.value)">
          <text class="type-icon">{{ item.icon }}</text>
          <view class="type-info">
            <text class="type-name">{{ item.label }}</text>
            <text class="type-desc">{{ item.desc }}</text>
          </view>
        </view>
      </view>
      <view class="form-item">
        <text class="label">标题 <text class="required">*</text></text>
        <input v-model="form.title" class="input" placeholder="例如：帮取快递" />
      </view>
      <view class="form-item">
        <text class="label">取件信息</text>
        <input v-model="form.itemDesc" class="input" placeholder="取件码、手机号后四位、包裹大小" />
      </view>
    </view>

    <view class="section">
      <text class="section-title">系统定价</text>
      <view class="fee-notice">
        <text>{{ feeTip }}</text>
      </view>
      <view class="form-item">
        <text class="label">本次费用</text>
        <view class="system-fee">
          <text class="unit-left">¥</text>
          <text class="fee-value">{{ form.fee || 0 }}</text>
        </view>
      </view>
    </view>

    <view class="section">
      <text class="section-title">备注</text>
      <textarea v-model="form.remark" class="textarea" placeholder="其他补充说明（选填）" />
    </view>

    <view class="section">
      <text class="section-title">订单凭证图片</text>
      <view v-if="proofImagePath" class="proof-box">
        <image class="proof-preview" :src="proofImagePath" mode="aspectFill" @tap="previewProof" />
        <text class="proof-remove" @tap="removeProof">删除</text>
      </view>
      <view v-else class="proof-upload" @tap="chooseProof">上传取件码截图或包裹照片</view>
    </view>

    <button class="submit-btn" :loading="submitting" @tap="handleSubmit">确认下单 ¥{{ form.fee || 0 }}</button>
    <view class="safe-bottom"></view>

    <view v-if="pickerShow" class="modal-mask" @tap="pickerShow = false">
      <view class="addr-modal" @tap.stop>
        <text class="am-title">选择{{ pickerTarget === 'pickup' ? '取件' : '送达' }}地址</text>
                <view class="am-option" @tap="doMapPick">
          <text class="am-opt-icon">图</text>
          <view class="am-opt-info">
            <text class="am-opt-label">地图选址</text>
            <text class="am-opt-desc">微信地图选择位置</text>
          </view>
          <text class="am-opt-arrow">›</text>
        </view>
        <view class="am-cancel" @tap="pickerShow = false">取消</view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, reactive, ref, onMounted } from 'vue'
import { createOrder, fetchBicyclingRoute, fetchRewardSuggestion, uploadOrderAttachment } from '../../api/index'
import type { LoginUser } from '../../api/types'
import { calculateRouteRewardEstimate, estimateRouteDurationMinutes, formatRouteDistance } from '../../utils/routeRewardEstimate'

type CampusLoc = { name: string; detail: string; icon: string; latitude: number; longitude: number }
type Point = { latitude: number; longitude: number }

const DEFAULT_ESTIMATED_MINUTES = 30
const user = ref<LoginUser | null>(null)
const submitting = ref(false)
const pickerShow = ref(false)
const pickerTarget = ref<'pickup' | 'delivery'>('pickup')
const manualAddr = ref('')
const estimatedDistance = ref(0)
const estimatedRouteMinutes = ref(0)
const selectedPoints = reactive<{ pickup?: Point; delivery?: Point }>({})
const proofImagePath = ref('')
const form = reactive({ type: 'FETCH', pickupAddress: '', deliveryAddress: '', title: '', itemDesc: '取件码：\n手机尾号：', fee: 0, remark: '', estimatedMinutes: DEFAULT_ESTIMATED_MINUTES })
const taskTypeOptions = [
  { label: '代取快递', value: 'FETCH', icon: '取', desc: '取件码/快递柜' },
  { label: '食堂带饭', value: 'FOOD', icon: '饭', desc: '餐品代取送达' },
  { label: '排队代办', value: 'QUEUE', icon: '排', desc: '排队取号代办' },
  { label: '其他任务', value: 'OTHER', icon: '其', desc: '其他代取事项' },
]
function chooseTaskType(type: string) {
  const option = taskTypeOptions.find(item => item.value === type)
  const autoTitles = taskTypeOptions.map(item => item.label)
  const shouldSyncTitle = !form.title.trim() || autoTitles.includes(form.title.trim())
  form.type = type
  if (option && shouldSyncTitle) form.title = option.label
}
function taskTypeLabel() {
  return taskTypeOptions.find(item => item.value === form.type)?.label || '代取快递'
}

const campusLocs: CampusLoc[] = [
  { name: '华东交通大学南区体育馆', detail: '南区体育馆一楼', icon: '体', latitude: 28.7428, longitude: 115.8611 },
  { name: '华东交通大学图书馆', detail: '图书馆正门', icon: '书', latitude: 28.7465, longitude: 115.8602 },
  { name: '南区学生宿舍1栋', detail: '1栋楼下', icon: '宿', latitude: 28.7446, longitude: 115.8622 },
  { name: '南区学生宿舍5栋', detail: '5栋楼下', icon: '宿', latitude: 28.7438, longitude: 115.8616 },
  { name: '北区学生宿舍12栋', detail: '12栋楼下', icon: '宿', latitude: 28.7486, longitude: 115.8587 },
  { name: '第一教学楼', detail: '一教正门', icon: '教', latitude: 28.7458, longitude: 115.8598 },
  { name: '第二教学楼', detail: '二教侧门', icon: '教', latitude: 28.7462, longitude: 115.8593 },
  { name: '学生食堂一楼', detail: '一食堂正门', icon: '食', latitude: 28.7451, longitude: 115.8612 },
  { name: '学生食堂二楼', detail: '二食堂正门', icon: '食', latitude: 28.7451, longitude: 115.8612 },
  { name: '北区快递驿站', detail: '菜鸟驿站', icon: '驿', latitude: 28.7482, longitude: 115.8593 },
  { name: '南区快递柜', detail: '丰巢快递柜', icon: '柜', latitude: 28.7439, longitude: 115.862 },
  { name: '校医院', detail: '校医院门口', icon: '医', latitude: 28.7474, longitude: 115.8588 },
]

const roadNodes = [
  { id: 'south_gate', latitude: 28.7419, longitude: 115.861 },
  { id: 'gym', latitude: 28.7428, longitude: 115.8611 },
  { id: 'south_dorm', latitude: 28.7442, longitude: 115.8618 },
  { id: 'south_axis', latitude: 28.7451, longitude: 115.8612 },
  { id: 'library', latitude: 28.7465, longitude: 115.8602 },
  { id: 'north_axis', latitude: 28.7476, longitude: 115.8594 },
  { id: 'north_express', latitude: 28.7482, longitude: 115.8593 },
  { id: 'north_dorm', latitude: 28.7486, longitude: 115.8587 },
  { id: 'teaching_one', latitude: 28.7458, longitude: 115.8598 },
  { id: 'teaching_two', latitude: 28.7462, longitude: 115.8593 },
  { id: 'hospital', latitude: 28.7474, longitude: 115.8588 },
  { id: 'south_locker', latitude: 28.7439, longitude: 115.862 },
]

const roadEdges = [
  ['south_gate', 'gym'], ['gym', 'south_dorm'], ['south_dorm', 'south_axis'], ['south_axis', 'library'],
  ['library', 'north_axis'], ['north_axis', 'north_express'], ['north_express', 'north_dorm'],
  ['south_axis', 'teaching_one'], ['teaching_one', 'teaching_two'], ['teaching_two', 'north_axis'],
  ['north_axis', 'hospital'], ['gym', 'south_locker'], ['south_locker', 'south_dorm'],
]

const feeTip = computed(() => {
  if (!form.pickupAddress || !form.deliveryAddress) return '选择取件和送达地址后自动定价'
  if (!estimatedDistance.value) return '未匹配到完整校园坐标，等待系统定价，不支持手动加价'
  return `已按约${formatRouteDistance(estimatedDistance.value)}路线预估，预计${form.estimatedMinutes}分钟，系统定价¥${form.fee}，不支持手动修改`
})

function openPicker(target: 'pickup' | 'delivery') {
  pickerTarget.value = target
  manualAddr.value = ''
  pickerShow.value = true
}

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

function doMapPick() {
  uni.chooseLocation({
    success: (res) => {
      const address = [res.name, res.address].filter(Boolean).join(' ').trim()
      if (!address) {
        uni.showToast({ title: '未获取到地址', icon: 'none' })
        return
      }
      const point = { latitude: Number(res.latitude || 0), longitude: Number(res.longitude || 0) }
      if (pickerTarget.value === 'pickup') {
        form.pickupAddress = address
        selectedPoints.pickup = point.latitude && point.longitude ? point : matchLoc(address)
      } else {
        form.deliveryAddress = address
        selectedPoints.delivery = point.latitude && point.longitude ? point : matchLoc(address)
      }
      pickerShow.value = false
      applyEstimatedFee()
      uni.showToast({ title: '选址成功', icon: 'success' })
    },
    fail: (err: any) => {
      if (String(err?.errMsg || '').includes('cancel')) return
      uni.showToast({ title: '地图选址失败，请检查定位权限', icon: 'none' })
    },
  })
}
async function applyRewardSuggestion() {
  await applyEstimatedFee()
  try {
    const suggestion = await fetchRewardSuggestion({
      taskType: form.type,
      estimatedMinutes: form.estimatedMinutes,
      isUrgent: 0,
      distanceMeters: estimatedDistance.value || undefined,
    })
    if (suggestion?.suggestedReward) {
      const estimate = calculateRouteRewardEstimate({
        taskType: form.type,
        routeDistanceMeters: estimatedDistance.value,
        routeDurationMinutes: estimatedRouteMinutes.value,
        backendSuggestedReward: suggestion.suggestedReward,
        backendBaseReward: suggestion.baseReward,
        isUrgent: 0,
      })
      form.estimatedMinutes = estimate.estimatedMinutes
      form.fee = estimate.suggestedReward
    }
  } catch (e) {
    // 建议报酬失败时保留页面本地估算，不阻断下单。
  }
}

async function applyEstimatedFee() {
  const pickup = selectedPoints.pickup || matchLoc(form.pickupAddress)
  const delivery = selectedPoints.delivery || matchLoc(form.deliveryAddress)
  if (!pickup || !delivery) {
    estimatedDistance.value = 0
    estimatedRouteMinutes.value = 0
    form.estimatedMinutes = DEFAULT_ESTIMATED_MINUTES
    return
  }
  const route = await resolveRouteEstimate(pickup, delivery)
  estimatedDistance.value = route.distanceMeters
  estimatedRouteMinutes.value = route.durationMinutes
  const estimate = calculateRouteRewardEstimate({
    taskType: form.type,
    routeDistanceMeters: estimatedDistance.value,
    routeDurationMinutes: estimatedRouteMinutes.value,
    isUrgent: 0,
  })
  form.estimatedMinutes = estimate.estimatedMinutes
  form.fee = estimate.suggestedReward
}

async function resolveRouteEstimate(pickup: Point, delivery: Point) {
  try {
    const route = await fetchBicyclingRoute({
      originLat: pickup.latitude,
      originLng: pickup.longitude,
      destinationLat: delivery.latitude,
      destinationLng: delivery.longitude,
    })
    const distanceMeters = Number(route?.distanceMeters || 0)
    if (distanceMeters > 0) {
      return {
        distanceMeters,
        durationMinutes: Math.ceil(Number(route?.durationSeconds || 0) / 60) || estimateRouteDurationMinutes(distanceMeters),
      }
    }
  } catch (e) {}
  const distanceMeters = routeDistance(pickup, delivery)
  return {
    distanceMeters,
    durationMinutes: estimateRouteDurationMinutes(distanceMeters),
  }
}

function matchLoc(address: string): CampusLoc | undefined {
  const text = normalizeAddress(address)
  return campusLocs.find(loc => {
    const name = normalizeAddress(loc.name)
    const detail = normalizeAddress(loc.detail)
    return text.includes(name) || name.includes(text) || (detail && text.includes(detail)) || locationAliases(loc).some(alias => text.includes(alias))
  })
}

function normalizeAddress(value: string) {
  return String(value || '').replace(/[^\u4e00-\u9fa5a-zA-Z0-9]/g, '').toLowerCase()
}

function locationAliases(loc: CampusLoc) {
  const aliases: string[] = []
  if (loc.name.includes('体育馆')) aliases.push('体育馆', '南区体育馆')
  if (loc.name.includes('图书馆')) aliases.push('图书馆')
  if (loc.name.includes('学生宿舍1栋')) aliases.push('1栋', '宿舍1栋', '一栋')
  if (loc.name.includes('学生宿舍5栋')) aliases.push('5栋', '宿舍5栋', '五栋')
  if (loc.name.includes('学生宿舍12栋')) aliases.push('12栋', '宿舍12栋', '十二栋')
  if (loc.name.includes('第一教学楼')) aliases.push('一教', '第一教学楼')
  if (loc.name.includes('第二教学楼')) aliases.push('二教', '第二教学楼')
  if (loc.name.includes('食堂一楼')) aliases.push('一食堂', '食堂一楼')
  if (loc.name.includes('食堂二楼')) aliases.push('二食堂', '食堂二楼')
  if (loc.name.includes('北区快递驿站')) aliases.push('北区快递', '菜鸟驿站', '快递驿站')
  if (loc.name.includes('南区快递柜')) aliases.push('南区快递', '丰巢', '快递柜')
  if (loc.name.includes('校医院')) aliases.push('校医院')
  return aliases.map(normalizeAddress)
}

function routeDistance(start: Point, target: Point) {
  const route = buildCampusRoute(start, target)
  return route.slice(1).reduce((sum, point, index) => sum + distance(route[index], point), 0)
}

function distance(a: Point, b: Point) {
  const lat = 111000 * (a.latitude - b.latitude)
  const lng = 111000 * (a.longitude - b.longitude) * Math.cos((a.latitude + b.latitude) * Math.PI / 360)
  return Math.sqrt(lat * lat + lng * lng)
}

function nearestRoadNode(point: Point) {
  return roadNodes.reduce((best, node) => distance(point, node) < distance(point, best) ? node : best, roadNodes[0])
}

function shortestRoadPath(startId: string, endId: string) {
  const dist: Record<string, number> = {}
  const prev: Record<string, string> = {}
  const queue = new Set(roadNodes.map(node => node.id))
  roadNodes.forEach(node => { dist[node.id] = node.id === startId ? 0 : Infinity })
  const neighbors = (id: string) => roadEdges.filter(edge => edge[0] === id || edge[1] === id).map(edge => edge[0] === id ? edge[1] : edge[0])

  while (queue.size) {
    const current = Array.from(queue).sort((a, b) => dist[a] - dist[b])[0]
    if (!current || current === endId || !Number.isFinite(dist[current])) break
    queue.delete(current)
    neighbors(current).forEach(next => {
      const currentNode = roadNodes.find(node => node.id === current)
      const nextNode = roadNodes.find(node => node.id === next)
      if (!currentNode || !nextNode) return
      const alt = dist[current] + distance(currentNode, nextNode)
      if (alt < dist[next]) {
        dist[next] = alt
        prev[next] = current
      }
    })
  }

  const path = [endId]
  while (path[0] !== startId && prev[path[0]]) path.unshift(prev[path[0]])
  return path.map(id => roadNodes.find(node => node.id === id)).filter(Boolean) as Point[]
}

function buildCampusRoute(start: Point, target: Point) {
  const startNode = nearestRoadNode(start)
  const endNode = nearestRoadNode(target)
  return [start, ...shortestRoadPath(startNode.id, endNode.id), target]
}

function chooseProof() {
  uni.chooseImage({ count: 1, sizeType: ['compressed'], success: (res) => { proofImagePath.value = res.tempFilePaths[0] } })
}

function removeProof() {
  proofImagePath.value = ''
}

function previewProof() {
  if (proofImagePath.value) uni.previewImage({ urls: [proofImagePath.value], current: proofImagePath.value })
}

async function handleSubmit() {
  if (!form.pickupAddress) { uni.showToast({ title: '请选择取件地址', icon: 'none' }); return }
  if (!form.deliveryAddress) { uni.showToast({ title: '请选择送达地址', icon: 'none' }); return }
  if (!form.title.trim()) { uni.showToast({ title: '请输入标题', icon: 'none' }); return }
  if (!user.value) { uni.showToast({ title: '请先登录', icon: 'none' }); return }
  if (submitting.value) return
  submitting.value = true
  try {
    await applyRewardSuggestion()
    const created = await createOrder({
      requesterId: user.value.id,
      type: form.type,
      title: form.title.trim(),
      pickupAddress: form.pickupAddress,
      pickupLatitude: selectedPoints.pickup?.latitude,
      pickupLongitude: selectedPoints.pickup?.longitude,
      deliveryAddress: form.deliveryAddress,
      deliveryLatitude: selectedPoints.delivery?.latitude,
      deliveryLongitude: selectedPoints.delivery?.longitude,
      itemDesc: form.itemDesc || '取件码：\n手机尾号：',
      fee: form.fee,
      remark: form.remark,
      estimatedMinutes: form.estimatedMinutes,
      isUrgent: 0,
    })
    if (proofImagePath.value) await uploadOrderAttachment(created.id, 'PUBLISH_PROOF', proofImagePath.value)
    uni.showToast({ title: '下单成功', icon: 'success' })
    setTimeout(() => uni.switchTab({ url: '/pages/my-orders/index' }), 1200)
  } catch (e: any) {
    uni.showToast({ title: e.message || '下单失败', icon: 'error' })
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  try {
    const cached = uni.getStorageSync('currentUser')
    if (cached) user.value = JSON.parse(cached)
    const pages = getCurrentPages()
    const page = pages[pages.length - 1] as any
    const opts = page.options || {}
    if (opts.pickup) form.pickupAddress = decodeURIComponent(opts.pickup)
    if (opts.to || opts.delivery) form.deliveryAddress = decodeURIComponent(opts.to || opts.delivery)
    if (opts.pickupLat && opts.pickupLng) selectedPoints.pickup = { latitude: Number(opts.pickupLat), longitude: Number(opts.pickupLng) }
    if (opts.deliveryLat && opts.deliveryLng) selectedPoints.delivery = { latitude: Number(opts.deliveryLat), longitude: Number(opts.deliveryLng) }
    if (opts.title) form.title = decodeURIComponent(opts.title)
    if (opts.desc) form.itemDesc = decodeURIComponent(opts.desc)
    selectedPoints.pickup = selectedPoints.pickup || matchLoc(form.pickupAddress)
    selectedPoints.delivery = selectedPoints.delivery || matchLoc(form.deliveryAddress)
    applyEstimatedFee()
    if (opts.remark) form.remark = decodeURIComponent(opts.remark)
  } catch (e) {}
})
</script>

<style scoped>
.publish-page{background:#F5F5F5;min-height:100vh;padding-bottom:40rpx}
.mode-header{display:flex;align-items:center;padding:30rpx;gap:20rpx;background:linear-gradient(135deg,#4A90D9,#357ABD)}
.mode-icon{width:64rpx;height:64rpx;border-radius:18rpx;background:#FFF;color:#357ABD;font-size:32rpx;font-weight:800;display:flex;align-items:center;justify-content:center}.mode-title{font-size:36rpx;font-weight:800;display:block;color:#FFF}.mode-desc{font-size:24rpx;display:block;margin-top:4rpx;color:rgba(255,255,255,.85)}
.section{margin:20rpx 24rpx;background:#FFF;border-radius:20rpx;padding:24rpx}.section-title{font-size:28rpx;font-weight:700;color:#333;display:block;margin-bottom:16rpx}.required{color:#FF6B6B}
.type-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:14rpx;margin-bottom:18rpx}
.type-chip{display:flex;align-items:center;gap:12rpx;padding:18rpx 16rpx;border-radius:16rpx;background:#F8F8F8;border:2rpx solid transparent}
.type-chip.active{background:#FFF8E1;border-color:#FFC300}
.type-icon{width:42rpx;height:42rpx;border-radius:21rpx;background:#EEE;color:#666;font-size:22rpx;font-weight:800;display:flex;align-items:center;justify-content:center;flex-shrink:0}
.type-chip.active .type-icon{background:#FFC300;color:#333}
.type-info{display:flex;flex-direction:column;gap:4rpx;min-width:0}
.type-name{font-size:25rpx;color:#333;font-weight:700}
.type-desc{font-size:20rpx;color:#999;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.addr-card{display:flex;align-items:center;padding:20rpx 0;border-bottom:1rpx solid #F0F0F0;gap:16rpx}.addr-card:last-child{border-bottom:none}
.addr-dot{width:44rpx;height:44rpx;border-radius:22rpx;display:flex;align-items:center;justify-content:center;font-size:24rpx;font-weight:700;color:#FFF;flex-shrink:0}.addr-dot.pickup{background:#333}.addr-dot.delivery{background:#4A90D9}
.addr-content{flex:1}.addr-label{font-size:24rpx;color:#999;display:block;margin-bottom:4rpx}.addr-text{font-size:28rpx;color:#333}.addr-text.placeholder{color:#CCC;font-size:26rpx}.addr-arrow{font-size:36rpx;color:#CCC}
.form-item{display:flex;align-items:center;padding:18rpx 0;border-bottom:1rpx solid #F0F0F0}.form-item:last-child{border-bottom:none}.label{font-size:26rpx;color:#666;width:140rpx;flex-shrink:0}.input{flex:1;font-size:26rpx;color:#333;text-align:right}
.fee-notice{padding:12rpx 16rpx;background:#E8F0FE;border-radius:10rpx;margin-bottom:12rpx;font-size:22rpx;color:#4A90D9}.system-fee{flex:1;display:flex;align-items:center;justify-content:flex-end;gap:4rpx}.unit-left{font-size:30rpx;font-weight:700;color:#4A90D9}.fee-value{font-size:36rpx;font-weight:700;color:#333;text-align:right}
.textarea{width:100%;height:150rpx;background:#F8F8F8;border-radius:12rpx;padding:16rpx;font-size:26rpx;box-sizing:border-box}.submit-btn{width:calc(100% - 48rpx);margin:30rpx 24rpx;height:88rpx;line-height:88rpx;background:linear-gradient(135deg,#4A90D9,#357ABD);border-radius:44rpx;font-size:32rpx;font-weight:700;color:#FFF;border:none;text-align:center}.safe-bottom{height:60rpx}
.proof-upload{height:120rpx;border:2rpx dashed #DDD;border-radius:16rpx;display:flex;align-items:center;justify-content:center;color:#999;font-size:26rpx;background:#FAFAFA}.proof-box{display:flex;align-items:center;gap:20rpx}.proof-preview{width:160rpx;height:160rpx;border-radius:14rpx;background:#F5F5F5}.proof-remove{font-size:26rpx;color:#FF6B6B}
.am-option{display:flex;align-items:center;padding:20rpx 16rpx;border-radius:14rpx;margin-bottom:10rpx;background:#F8F8F8;gap:14rpx}.am-opt-icon{width:40rpx;height:40rpx;border-radius:12rpx;background:#E8F0FE;color:#357ABD;font-size:22rpx;font-weight:800;display:flex;align-items:center;justify-content:center;flex-shrink:0}.am-opt-info{display:flex;flex-direction:column;gap:4rpx;flex:1}.am-opt-label{font-size:28rpx;color:#333;font-weight:600}.am-opt-desc{font-size:22rpx;color:#999}.am-opt-arrow{font-size:34rpx;color:#CCC}.modal-mask{position:fixed;top:0;left:0;right:0;bottom:0;background:rgba(0,0,0,.45);display:flex;align-items:flex-end;justify-content:center;z-index:200}.addr-modal{width:100%;background:#FFF;border-radius:32rpx 32rpx 0 0;padding:30rpx;max-height:85vh;display:flex;flex-direction:column}.am-title{font-size:32rpx;font-weight:700;color:#333;display:block;margin-bottom:20rpx;text-align:center}.am-section-label{font-size:24rpx;color:#999;margin:16rpx 0 10rpx}.loc-list{max-height:460rpx}.loc-item{display:flex;align-items:center;justify-content:space-between;padding:22rpx 16rpx;border-radius:14rpx;margin-bottom:8rpx;background:#F8F8F8}.loc-left{display:flex;align-items:center;gap:14rpx;flex:1}.loc-icon{width:40rpx;height:40rpx;border-radius:12rpx;background:#E8F0FE;color:#357ABD;font-size:22rpx;font-weight:800;display:flex;align-items:center;justify-content:center}.loc-info{display:flex;flex-direction:column;gap:4rpx}.loc-name{font-size:28rpx;color:#333;font-weight:500}.loc-detail{font-size:22rpx;color:#999}.loc-check{font-size:28rpx;color:#34C759;font-weight:700}.manual-row{display:flex;align-items:center;gap:16rpx;margin:8rpx 0 16rpx}.mp-input-inline{flex:1;height:72rpx;background:#F8F8F8;border-radius:14rpx;padding:0 20rpx;font-size:26rpx}.mp-ok-inline{padding:14rpx 32rpx;background:#4A90D9;color:#FFF;border-radius:14rpx;font-size:26rpx;font-weight:700;flex-shrink:0}.am-cancel{text-align:center;padding:24rpx 0 10rpx;font-size:28rpx;color:#999}
</style>
