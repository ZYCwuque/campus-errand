<script setup lang="ts">
/**
 * 订单卡片组件。
 *
 * 同一个组件支持任务大厅(pool)和我的任务(mine)两种模式：
 * - pool 模式突出报酬、路线和接单资格；
 * - mine 模式突出当前状态和下一步可操作按钮。
 *
 * 组件只发出事件，不直接调用接口，避免展示组件承担业务副作用。
 */
import { Calendar, Clock, Location, Opportunity } from '@element-plus/icons-vue'
import { computed } from 'vue'
import type { Dispute, ErrandOrder, LoginUser, RunnerEligibility } from '../../api/types'
import { formatDate, formatMoney } from '../../utils/format'
import { canDispute, isHelpLikeOrder, orderHint } from '../../utils/orderStatus'
import OrderStatusTag from './OrderStatusTag.vue'

const props = defineProps<{
  order: ErrandOrder
  currentUser: LoginUser
  mode: 'pool' | 'mine'
  disputesByOrder?: Record<number, Dispute[]>
  runnerEligible?: boolean
  runnerIneligibleReason?: string
  orderEligibility?: RunnerEligibility
  pendingOrderIds?: Record<number, boolean>
}>()

const taskTypeTheme: Record<string, 'success' | 'warning' | 'info' | 'danger'> = {
  EXPRESS: 'danger',
  FETCH: 'success',
  SEND: 'success',
  FOOD: 'warning',
  SHOPPING: 'warning',
  HELP: 'info',
}

const taskTypeText: Record<string, string> = {
  EXPRESS: '1对1急送',
  FETCH: '代取快递',
  SEND: '帮送',
  FOOD: '食堂代买',
  SHOPPING: '代买采购',
  HELP: '帮个忙',
  DOCUMENT: '文件代送',
  QUEUE: '排队代办',
  OTHER: '其他任务',
}

const isRequester = computed(() => props.order.requesterId === props.currentUser.id)
const isRunner = computed(() => props.order.runnerId === props.currentUser.id)
const isHelpOrder = computed(() => isHelpLikeOrder(props.order))
const actorText = computed(() => {
  if (isRequester.value) return '我是发布者'
  if (isRunner.value) return '我是跑腿员'
  return '关联任务'
})
// 在前端提前给跑腿员展示不可接单原因；后端接单接口仍会做强校验。
const poolAcceptReason = computed(() => {
  if (props.mode !== 'pool') return ''
  if (props.order.requesterId === props.currentUser.id) return '不能接自己发布的任务'
  if (props.order.status !== 'PENDING') return '订单不是待接单状态，无法接单'
  if (props.runnerEligible === false) return props.runnerIneligibleReason || '当前不满足接单条件'
  if (props.orderEligibility && !props.orderEligibility.eligible) return props.orderEligibility.reason || '该任务不满足顺路接单规则'
  return ''
})
const poolCanAccept = computed(() => props.mode !== 'pool' || !poolAcceptReason.value)
const orderPending = computed(() => Boolean(props.pendingOrderIds?.[props.order.id]))
const routeCheckType = computed(() => {
  if (!props.orderEligibility) return 'info'
  if (!props.orderEligibility.eligible) return 'danger'
  if (props.orderEligibility.firstOrderWillTimeout) return 'warning'
  return props.orderEligibility.ongoingOrderCount > 0 ? 'success' : 'info'
})
const routeCheckTitle = computed(() => {
  if (!props.orderEligibility) return '接单耗时校验中'
  if (props.orderEligibility.routeSummary) return props.orderEligibility.routeSummary
  return props.orderEligibility.eligible ? '可接单' : props.orderEligibility.reason
})
// 后端用逗号字符串存储标签，前端统一转成数组用于展示。
const tagList = computed(() => (props.order.tags || '').split(',').map((item) => item.trim()).filter(Boolean))
const addOnHintTag = computed(() => {
  if (!props.order.runnerId || !['ACCEPTED', 'PICKED_UP', 'DELIVERED'].includes(props.order.status)) return ''
  if (tagList.value.includes('已有加带请求')) return '已有加带请求'
  return '可顺路加带'
})

defineEmits<{
  'view-detail': [order: ErrandOrder]
  accept: [order: ErrandOrder]
  cancel: [order: ErrandOrder]
  pickup: [order: ErrandOrder]
  deliver: [order: ErrandOrder]
  complete: [order: ErrandOrder]
  rate: [order: ErrandOrder]
  dispute: [order: ErrandOrder]
}>()
</script>

<template>
  <article class="order-card" :class="mode === 'pool' ? 'order-card-pool' : 'order-card-mine'">
    <header class="order-card-head">
      <div class="order-head-main">
        <strong class="order-card-title">{{ order.title }}</strong>
        <small v-if="mode === 'mine'" class="order-no">订单号：{{ order.orderNo }}</small>
      </div>
      <div class="order-card-tags">
        <el-tag :type="taskTypeTheme[order.type] || 'info'" effect="plain">{{ taskTypeText[order.type] || order.type }}</el-tag>
        <el-tag v-if="order.isUrgent === 1" type="danger" effect="dark">加急</el-tag>
        <el-tag v-if="order.isTimeout === 1" type="danger">超时</el-tag>
        <OrderStatusTag
          :status="order.status"
          :order="order"
          :current-user-id="currentUser.id"
          :disputes-by-order="disputesByOrder"
        />
      </div>
    </header>
    <div v-if="tagList.length" class="order-tag-list">
      <el-tag v-for="tag in tagList" :key="`${order.id}-${tag}`" size="small" effect="plain">{{ tag }}</el-tag>
      <el-tag v-if="addOnHintTag && !tagList.includes(addOnHintTag)" size="small" type="success" effect="plain">{{ addOnHintTag }}</el-tag>
    </div>
    <div v-else-if="addOnHintTag" class="order-tag-list">
      <el-tag size="small" type="success" effect="plain">{{ addOnHintTag }}</el-tag>
    </div>

    <section v-if="order.type === 'HELP'" class="route-box">
      <div class="route-line route-target">
        <el-icon><Location /></el-icon>
        <span>服务地址：{{ order.deliveryLocationName || order.deliveryAddress || order.pickupAddress }}</span>
      </div>
    </section>
    <section v-else class="route-box">
      <div class="route-line">
        <el-icon><Location /></el-icon>
        <span>{{ order.pickupLocationName || order.pickupAddress }}</span>
      </div>
      <div class="route-arrow">→</div>
      <div class="route-line route-target">
        <el-icon><Location /></el-icon>
        <span>{{ order.deliveryLocationName || order.deliveryAddress }}</span>
      </div>
    </section>

    <p class="muted order-item-desc">{{ order.itemDesc || '暂无物品说明' }}</p>
    <p class="hint">{{ orderHint(order, { currentUserId: currentUser.id, disputesByOrder }) }}</p>

    <div v-if="mode === 'pool'" class="route-check-box" :class="`is-${routeCheckType}`">
      <div class="route-check-head">
        <strong>{{ routeCheckTitle }}</strong>
        <el-tag v-if="orderEligibility?.ongoingOrderCount" :type="routeCheckType" size="small">
          {{ orderEligibility.ongoingOrderCount > 0 ? '排队耗时校验' : '首单' }}
        </el-tag>
        <el-tag v-else type="info" size="small">首单可接</el-tag>
      </div>
      <div v-if="orderEligibility" class="route-check-meta">
        <span>手里订单剩余：{{ orderEligibility.extraMinutes || 0 }} 分钟</span>
        <span>{{ orderEligibility.firstOrderWillTimeout ? '新单会超时' : '新单不超时' }}</span>
      </div>
      <p v-if="orderEligibility?.routePreview">{{ orderEligibility.routePreview }}</p>
    </div>

    <div class="order-meta-grid">
      <div class="order-fee-block">
        <span>跑腿费用</span>
        <strong>{{ formatMoney(order.fee) }}</strong>
      </div>
      <div class="meta-item"><el-icon><Clock /></el-icon><span>{{ mode === 'pool' ? '接单预计耗时' : '预计耗时' }}：{{ order.estimatedMinutes }} 分钟</span></div>
      <div class="meta-item" v-if="mode !== 'pool' && order.deadline"><el-icon><Calendar /></el-icon><span>截止：{{ formatDate(order.deadline) }}</span></div>
      <div class="meta-item" v-if="order.createTime"><el-icon><Opportunity /></el-icon><span>创建：{{ formatDate(order.createTime) }}</span></div>
      <div class="meta-item" v-if="mode === 'mine'"><span>{{ actorText }}</span></div>
    </div>

    <div class="order-actions" v-if="mode === 'pool'">
      <el-button @click="$emit('view-detail', order)">查看详情</el-button>
      <el-button
        type="primary"
        :disabled="!poolCanAccept || orderPending"
        :loading="orderPending"
        :title="orderPending ? '订单操作处理中，请稍候' : poolAcceptReason"
        @click="$emit('accept', order)"
      >立即接单</el-button>
    </div>

    <div class="order-actions" v-else>
      <el-button v-if="(order.status === 'PENDING' && isRequester) || (order.status === 'ACCEPTED' && isRequester) || (order.status === 'ACCEPTED' && isRunner)" type="danger" plain :disabled="orderPending" @click="$emit('cancel', order)">
        {{ order.status === 'ACCEPTED' && isRunner ? '取消接单' : '取消订单' }}
      </el-button>
      <el-button v-if="order.status === 'ACCEPTED' && isRunner" type="primary" :disabled="orderPending" @click="$emit('pickup', order)">
        {{ isHelpOrder ? '开始处理' : '标记已取件' }}
      </el-button>
      <el-button v-if="order.status === 'PICKED_UP' && isRunner" type="primary" :disabled="orderPending" @click="$emit('deliver', order)">
        {{ isHelpOrder ? '标记完成' : '标记已送达' }}
      </el-button>
      <el-button v-if="order.status === 'DELIVERED' && isRequester" type="success" :disabled="orderPending" @click="$emit('complete', order)">确认完成</el-button>
      <el-button v-if="order.status === 'COMPLETED'" @click="$emit('rate', order)">评价</el-button>
      <el-button v-if="canDispute(order)" type="danger" plain @click="$emit('dispute', order)">投诉</el-button>
      <el-button @click="$emit('view-detail', order)">详情</el-button>
    </div>
  </article>
</template>
