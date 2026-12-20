<script setup lang="ts">
import { Check, Close, Location, Plus } from '@element-plus/icons-vue'
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { createOrderAddOn, fetchOrderAddOns, handleOrderAddOn } from '../../api'
import AmapAddressPicker from '../common/AmapAddressPicker.vue'
import type { ErrandOrder, LoginUser, OrderAddOnRequest } from '../../api/types'
import { formatDate, formatMoney } from '../../utils/format'

const props = defineProps<{
  order: ErrandOrder
  currentUser: LoginUser
  active: boolean
}>()

const emit = defineEmits<{
  changed: []
  navigate: [addr: string, lat?: number, lng?: number]
}>()

const addOns = ref<OrderAddOnRequest[]>([])
const loading = ref(false)
const submitting = ref(false)
const errorText = ref('')
const pickupMapVisible = ref(false)
const deliveryMapVisible = ref(false)
const pickupPoint = ref<{ latitude: number; longitude: number } | null>(null)
const deliveryPoint = ref<{ latitude: number; longitude: number } | null>(null)

function onPickupPicked(addr: { address: string; latitude?: number; longitude?: number }) {
  form.pickupAddress = addr.address
  if (addr.latitude && addr.longitude) pickupPoint.value = { latitude: addr.latitude, longitude: addr.longitude }
  pickupMapVisible.value = false
}
function onDeliveryPicked(addr: { address: string; latitude?: number; longitude?: number }) {
  form.deliveryAddress = addr.address
  if (addr.latitude && addr.longitude) deliveryPoint.value = { latitude: addr.latitude, longitude: addr.longitude }
  deliveryMapVisible.value = false
}

const form = reactive({
  title: '',
  content: '',
  pickupAddress: '',
  deliveryAddress: '',
  extraFee: 2,
})
// 顺路模式：pickup=取件地址固定，delivery=送达地址固定
const matchMode = ref<'pickup' | 'delivery'>('delivery')
// 自由地址默认"由跑腿员自行选择"
const pickupAny = ref(true)
const deliveryAny = ref(true)

const activeStatuses = ['ACCEPTED', 'PICKED_UP']
const isRequester = computed(() => props.order.requesterId === props.currentUser.id)
const isRunner = computed(() => props.order.runnerId === props.currentUser.id)
const canCreate = computed(() => isRequester.value && Boolean(props.order.runnerId) && activeStatuses.includes(props.order.status))
const canHandle = computed(() => isRunner.value && activeStatuses.includes(props.order.status))
const pendingAddOns = computed(() => addOns.value.filter((item) => item.status === 'PENDING'))

function lockedAddress(mode: 'pickup' | 'delivery') {
  return mode === 'pickup'
    ? (props.order.pickupLocationName || props.order.pickupAddress || '原取件地址')
    : (props.order.deliveryLocationName || props.order.deliveryAddress || '原送达地址')
}

function currentPickupAddr() {
  if (matchMode.value === 'pickup') return lockedAddress('pickup')
  return pickupAny.value ? '由跑腿员自行选择' : form.pickupAddress
}
function currentDeliveryAddr() {
  if (matchMode.value === 'delivery') return lockedAddress('delivery')
  return deliveryAny.value ? '由跑腿员自行选择' : form.deliveryAddress
}

function resetForm() {
  form.title = ''
  form.content = ''
  form.pickupAddress = ''
  form.deliveryAddress = ''
  form.extraFee = 2
  pickupAny.value = true
  deliveryAny.value = true
  pickupPoint.value = null
  deliveryPoint.value = null
}

async function loadAddOns() {
  if (!props.order.runnerId) { addOns.value = []; return }
  loading.value = true
  errorText.value = ''
  try { addOns.value = await fetchOrderAddOns(props.order.id) }
  catch (error) { errorText.value = error instanceof Error ? error.message : '加带请求加载失败' }
  finally { loading.value = false }
}

async function submitAddOn() {
  const pa = currentPickupAddr(); const da = currentDeliveryAddr()
  if (!form.title.trim() || !form.content.trim() || !pa.trim() || !da.trim()) {
    ElMessage.warning('请补全标题和内容'); return
  }
  submitting.value = true
  try {
    await createOrderAddOn(props.order.id, {
      title: form.title.trim(), content: form.content.trim(),
      pickupAddress: pa, deliveryAddress: da,
      pickupLatitude: pickupPoint.value?.latitude, pickupLongitude: pickupPoint.value?.longitude,
      deliveryLatitude: deliveryPoint.value?.latitude, deliveryLongitude: deliveryPoint.value?.longitude,
      extraFee: Number(form.extraFee || 0), flexibleRoute: true,
    })
    ElMessage.success('加带请求已发送给跑腿员')
    resetForm()
    await loadAddOns()
    emit('changed')
  } catch (error) { ElMessage.error(error instanceof Error ? error.message : '加带请求提交失败') }
  finally { submitting.value = false }
}

async function handle(addOn: OrderAddOnRequest, action: 'ACCEPTED' | 'REJECTED' | 'CANCELED') {
  submitting.value = true
  try {
    await handleOrderAddOn(props.order.id, addOn.id, action)
    ElMessage.success(action === 'ACCEPTED' ? '已接受加带请求' : action === 'REJECTED' ? '已拒绝加带请求' : '已取消加带请求')
    await loadAddOns(); emit('changed')
  } catch (error) { ElMessage.error(error instanceof Error ? error.message : '处理加带请求失败') }
  finally { submitting.value = false }
}

function isAnyAddr(addr: string) { return addr === '由跑腿员自行选择' }

watch(
  () => [props.active, props.order.id, props.order.status],
  () => { resetForm(); if (props.active) void loadAddOns() },
  { immediate: true },
)
</script>

<template>
  <section class="drawer-block add-on-panel">
    <div class="block-title-row">
      <h3>顺路加带</h3>
      <el-tag v-if="pendingAddOns.length" type="warning">{{ pendingAddOns.length }} 个待处理</el-tag>
      <el-tag v-else-if="order.runnerId && activeStatuses.includes(order.status)" type="success" effect="plain">可顺路加带</el-tag>
    </div>

    <el-alert v-if="!order.runnerId" title="订单接单后才能发起顺路加带。" type="info" :closable="false" show-icon />

    <div v-else class="add-on-layout" v-loading="loading">
      <div class="add-on-list">
        <el-empty v-if="!addOns.length && !loading" description="暂无加带请求" :image-size="72" />
        <div v-for="item in addOns" :key="item.id" class="add-on-card" :class="`is-${item.status.toLowerCase()}`">
          <div class="add-on-card-head">
            <strong>{{ item.title }}</strong>
            <el-tag :type="item.status === 'PENDING' ? 'warning' : item.status === 'ACCEPTED' ? 'success' : 'info'" size="small">
              {{ {PENDING:'待处理',ACCEPTED:'已接受',REJECTED:'已拒绝',CANCELED:'已取消'}[item.status] || item.status }}
            </el-tag>
          </div>
          <p>{{ item.content }}</p>
          <div class="add-on-route">
            <span :style="{color: isAnyAddr(item.pickupAddress)?'#FF9500':''}">
              取：{{ item.pickupAddress }}
              <el-link v-if="isRunner && !isAnyAddr(item.pickupAddress)" type="primary" :underline="false" @click="emit('navigate', item.pickupAddress, item.pickupLatitude || order.pickupLatitude, item.pickupLongitude || order.pickupLongitude)">导航 ›</el-link>
            </span>
            <span :style="{color: isAnyAddr(item.deliveryAddress)?'#FF9500':''}">
              送：{{ item.deliveryAddress }}
              <el-link v-if="isRunner && !isAnyAddr(item.deliveryAddress)" type="primary" :underline="false" @click="emit('navigate', item.deliveryAddress, item.deliveryLatitude || order.deliveryLatitude, item.deliveryLongitude || order.deliveryLongitude)">导航 ›</el-link>
            </span>
          </div>
          <div class="add-on-meta">
            <span>{{ formatMoney(item.extraFee) }}</span>
            <span>{{ formatDate(item.createdAt) }}</span>
          </div>
          <div v-if="item.status === 'PENDING'" class="add-on-actions">
            <template v-if="canHandle">
              <el-button size="small" type="success" :icon="Check" :loading="submitting" @click="handle(item, 'ACCEPTED')">接受</el-button>
              <el-button size="small" type="danger" plain :icon="Close" :loading="submitting" @click="handle(item, 'REJECTED')">拒绝</el-button>
            </template>
            <el-button v-if="isRequester" size="small" plain :loading="submitting" @click="handle(item, 'CANCELED')">取消请求</el-button>
          </div>
        </div>
      </div>

      <div v-if="canCreate" class="add-on-form">
        <h4>发起加带请求</h4>
        <el-alert title="至少一个地址与主订单一致（顺路），另一个可自由选择" type="info" :closable="false" show-icon style="margin-bottom:12px" />

        <!-- 顺路模式切换 -->
        <div class="add-on-switch">
          <el-radio-group v-model="matchMode">
            <el-radio-button value="pickup">取件地址固定</el-radio-button>
            <el-radio-button value="delivery">送达地址固定</el-radio-button>
          </el-radio-group>
        </div>

        <!-- 取件地址 -->
        <div class="add-on-addr-block">
          <div class="add-on-addr-label">
            {{ matchMode === 'pickup' ? '取件地址（与主订单相同）' : '取件地址（自由选择）' }}
          </div>
          <template v-if="matchMode === 'pickup'">
            <el-input :model-value="lockedAddress('pickup')" disabled />
          </template>
          <template v-else>
            <div class="add-on-free-row">
              <el-radio-group v-model="pickupAny">
                <el-radio-button :value="true">随便（跑腿员自选）</el-radio-button>
                <el-radio-button :value="false">地图选址</el-radio-button>
              </el-radio-group>
              <el-alert v-if="pickupAny" title="由跑腿员自行选择" type="warning" :closable="false" show-icon style="margin-top:8px" />
              <div v-else style="margin-top:8px">
                <div v-if="form.pickupAddress" class="picked-addr">{{ form.pickupAddress }} <el-button size="small" text @click="form.pickupAddress=''">清除</el-button></div>
                <el-button :icon="Location" plain size="small" @click="pickupMapVisible=true">{{ form.pickupAddress ? '重新选址' : '地图选址' }}</el-button>
              </div>
            </div>
          </template>
        </div>

        <!-- 送达地址 -->
        <div class="add-on-addr-block">
          <div class="add-on-addr-label">
            {{ matchMode === 'delivery' ? '送达地址（与主订单相同）' : '送达地址（自由选择）' }}
          </div>
          <template v-if="matchMode === 'delivery'">
            <el-input :model-value="lockedAddress('delivery')" disabled />
          </template>
          <template v-else>
            <div class="add-on-free-row">
              <el-radio-group v-model="deliveryAny">
                <el-radio-button :value="true">随便（跑腿员自选）</el-radio-button>
                <el-radio-button :value="false">地图选址</el-radio-button>
              </el-radio-group>
              <el-alert v-if="deliveryAny" title="由跑腿员自行选择" type="warning" :closable="false" show-icon style="margin-top:8px" />
              <div v-else style="margin-top:8px">
                <div v-if="form.deliveryAddress" class="picked-addr">{{ form.deliveryAddress }} <el-button size="small" text @click="form.deliveryAddress=''">清除</el-button></div>
                <el-button :icon="Location" plain size="small" @click="deliveryMapVisible=true">{{ form.deliveryAddress ? '重新选址' : '地图选址' }}</el-button>
              </div>
            </div>
          </template>
        </div>

        <el-input v-model="form.title" maxlength="80" placeholder="例如：同一食堂再带一杯奶茶" />
        <el-input v-model="form.content" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="写清楚要加带什么、规格数量和注意事项" />
        <el-button type="primary" :icon="Plus" :loading="submitting" @click="submitAddOn">发送加带请求</el-button>
      </div>
    </div>

    <el-alert v-if="errorText" class="drawer-hint" :title="errorText" type="warning" :closable="false" show-icon />

    <AmapAddressPicker v-model="pickupMapVisible" title="地图选择加带取件地址" @select="onPickupPicked" />
    <AmapAddressPicker v-model="deliveryMapVisible" title="地图选择加带送达地址" @select="onDeliveryPicked" />
  </section>
</template>

<style scoped>
.add-on-addr-block {
  margin-bottom: 12px;
}
.add-on-addr-label {
  font-size: 13px;
  color: #666;
  margin-bottom: 6px;
  font-weight: 600;
}
.add-on-switch {
  margin-bottom: 14px;
}
.add-on-free-row {
  margin-bottom: 4px;
}
.add-on-panel .el-input,
.add-on-panel .el-textarea {
  margin-bottom: 10px;
}
.add-on-route span {
  display: inline-block;
  margin-right: 16px;
}
.picked-addr {
  font-size: 13px;
  color: #333;
  margin-bottom: 6px;
}
</style>
