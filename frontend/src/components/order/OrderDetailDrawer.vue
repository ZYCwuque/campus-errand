<script setup lang="ts">
/**
 * 订单详情抽屉。
 *
 * 抽屉承载订单基础信息、路线、凭证、状态轨迹、投诉记录和可操作按钮。
 * 订单日志、投诉和附件由父组件加载后传入，组件内部不发请求，
 * 这样任务大厅和我的任务都可以复用同一套详情展示。
 */
import { Location, Tickets } from '@element-plus/icons-vue'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { fetchOrderAttachmentContent } from '../../api'
import type { Dispute, ErrandOrder, LoginUser, OrderAttachment, OrderStatusLog } from '../../api/types'
import { formatDate, formatMoney } from '../../utils/format'
import { canDispute, isHelpLikeOrder, orderHint } from '../../utils/orderStatus'
import OrderAddOnPanel from './OrderAddOnPanel.vue'
import OrderChatPanel from './OrderChatPanel.vue'
import OrderStatusTag from './OrderStatusTag.vue'
import OrderTimeline from './OrderTimeline.vue'
import RunnerLocationMap from './RunnerLocationMap.vue'

const props = defineProps<{
  modelValue: boolean
  loading: boolean
  order: ErrandOrder | null
  logs: OrderStatusLog[]
  disputes: Dispute[]
  attachments: OrderAttachment[]
  currentUser: LoginUser
  disputesByOrder?: Record<number, Dispute[]>
  pendingOrderIds?: Record<number, boolean>
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  cancel: [order: ErrandOrder]
  pickup: [order: ErrandOrder]
  deliver: [order: ErrandOrder]
  complete: [order: ErrandOrder]
  rate: [order: ErrandOrder]
  dispute: [order: ErrandOrder]
  statusNote: [order: ErrandOrder, remark: string]
  collaborationChanged: [order: ErrandOrder]
  navigateAddOn: [addr: string, lat?: number, lng?: number]
}>()

const viewportWidth = ref(typeof window === 'undefined' ? 1200 : window.innerWidth)
const attachmentImageUrls = ref<Record<number, string>>({})
const attachmentLoadFailed = ref<Record<number, boolean>>({})
const navTarget = ref<{ address: string; latitude?: number; longitude?: number } | null>(null)
const previewVisible = ref(false)
const showDisputes = ref(false)
let attachmentLoadVersion = 0

// 详情页承载地图、聊天、加带和状态操作，桌面端使用大面积工作台布局，减少纵向滚动。
const drawerSize = computed(() => {
  if (viewportWidth.value <= 860) return '100%'
  if (viewportWidth.value <= 1280) return '94%'
  return '92%'
})
const isRequester = computed(() => props.order ? props.order.requesterId === props.currentUser.id : false)
const isRunner = computed(() => props.order ? props.order.runnerId === props.currentUser.id : false)
const orderPending = computed(() => Boolean(props.order && props.pendingOrderIds?.[props.order.id]))
const canCurrentUserDispute = computed(() => Boolean(
  props.order
  && props.currentUser.role !== 'ADMIN'
  && (isRequester.value || isRunner.value)
  && canDispute(props.order),
))
const currentHint = computed(() => {
  if (!props.order) return ''
  return orderHint(props.order, { currentUserId: props.currentUser.id, disputesByOrder: props.disputesByOrder })
})
const tagList = computed(() => (props.order?.tags || '').split(',').map((item) => item.trim()).filter(Boolean))
const attachmentPreviewUrls = computed(() => props.attachments
  .map((item) => attachmentImageUrls.value[item.id])
  .filter((url): url is string => Boolean(url)))
const isHelpOrder = computed(() => isHelpLikeOrder(props.order))
// 轻量沟通备注：复用订单状态轨迹和通知，不引入复杂即时聊天。
const quickNotes = computed(() => isHelpOrder.value
  ? ['已开始处理', '处理中', '联系不上发布者', '快完成了']
  : ['已到达取件点', '排队中', '联系不上发布者', '快到楼下'])
const showQuickNotes = computed(() => Boolean(props.order && isRunner.value && ['ACCEPTED', 'PICKED_UP', 'DELIVERED'].includes(props.order.status)))
const hasAbnormalNote = computed(() => props.logs.some((item) => /联系不上|异常|无法/.test(item.remark || '')))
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

function onResize() {
  viewportWidth.value = window.innerWidth
}

function closeDrawer() {
  emit('update:modelValue', false)
}

function revokeAttachmentImageUrls() {
  Object.values(attachmentImageUrls.value).forEach((url) => URL.revokeObjectURL(url))
  attachmentImageUrls.value = {}
  attachmentLoadFailed.value = {}
}

async function loadAttachmentImages() {
  const currentVersion = ++attachmentLoadVersion
  revokeAttachmentImageUrls()
  if (!props.attachments.length) return

  const nextUrls: Record<number, string> = {}
  const nextFailed: Record<number, boolean> = {}
  await Promise.all(props.attachments.map(async (item) => {
    try {
      const blob = await fetchOrderAttachmentContent(item.fileUrl)
      if (currentVersion !== attachmentLoadVersion) return
      nextUrls[item.id] = URL.createObjectURL(blob)
    } catch {
      if (currentVersion !== attachmentLoadVersion) return
      nextFailed[item.id] = true
    }
  }))

  if (currentVersion !== attachmentLoadVersion) {
    Object.values(nextUrls).forEach((url) => URL.revokeObjectURL(url))
    return
  }
  attachmentImageUrls.value = nextUrls
  attachmentLoadFailed.value = nextFailed
}

onMounted(() => {
  window.addEventListener('resize', onResize)
})

watch(
  () => props.attachments.map((item) => `${item.id}:${item.fileUrl}`).join('|'),
  () => {
    void loadAttachmentImages()
  },
  { immediate: true },
)

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  attachmentLoadVersion += 1
  revokeAttachmentImageUrls()
})
</script>

<template>
  <el-drawer
    :model-value="modelValue"
    class="order-detail-drawer"
    :size="drawerSize"
    :with-header="false"
    :append-to-body="true"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <div class="drawer-wrap" v-loading="loading">
      <template v-if="order">
        <header class="drawer-head">
          <div class="drawer-title-col">
            <h2>{{ order.title }}</h2>
            <div class="drawer-subline">
              <OrderStatusTag
                :status="order.status"
                :order="order"
                :current-user-id="currentUser.id"
                :disputes-by-order="disputesByOrder"
              />
              <span>订单号：{{ order.orderNo }}</span>
            </div>
          </div>
          <el-button text @click="closeDrawer">关闭</el-button>
        </header>

        <div class="detail-workbench">
          <section class="detail-column detail-column-summary">
            <el-alert class="drawer-hint" :title="currentHint" type="info" :closable="false" show-icon />

            <section class="drawer-block detail-summary-card">
              <h3>基础信息</h3>
              <el-descriptions :column="2" border>
                <el-descriptions-item label="任务类型">{{ taskTypeText[order.type] || order.type }}</el-descriptions-item>
                <el-descriptions-item label="加急状态">
                  <el-tag :type="order.isUrgent === 1 ? 'danger' : 'info'">{{ order.isUrgent === 1 ? '加急任务' : '普通任务' }}</el-tag>
                </el-descriptions-item>
                <el-descriptions-item label="跑腿费用">{{ formatMoney(order.fee) }}</el-descriptions-item>
                <el-descriptions-item label="系统建议报酬">{{ formatMoney(order.suggestedReward || 0) }}</el-descriptions-item>
                <el-descriptions-item label="预计耗时">{{ order.estimatedMinutes }} 分钟</el-descriptions-item>
                <el-descriptions-item label="发布时间">{{ formatDate(order.createTime) }}</el-descriptions-item>
                <el-descriptions-item v-if="order.deadline" label="截止时间">{{ formatDate(order.deadline) }}</el-descriptions-item>
                <el-descriptions-item label="是否超时">
                  <el-tag :type="order.isTimeout === 1 ? 'danger' : 'info'">{{ order.isTimeout === 1 ? '已超时' : '正常' }}</el-tag>
                </el-descriptions-item>
                <el-descriptions-item v-if="order.status === 'CANCELED'" label="取消原因">{{ order.cancelReason || '无' }}</el-descriptions-item>
                <el-descriptions-item v-if="order.status === 'CANCELED'" label="取消角色">{{ order.cancelRole || '-' }}</el-descriptions-item>
                <el-descriptions-item v-if="order.status === 'CANCELED' && order.cancelAt" label="取消时间">{{ formatDate(order.cancelAt) }}</el-descriptions-item>
                <el-descriptions-item v-if="order.timeoutAt" label="超时时间">{{ formatDate(order.timeoutAt) }}</el-descriptions-item>
                <el-descriptions-item v-if="order.timeoutReason" :span="2" label="超时说明">{{ order.timeoutReason }}</el-descriptions-item>
                <el-descriptions-item v-if="tagList.length" :span="2" label="任务标签">
                  <el-space wrap>
                    <el-tag v-for="tag in tagList" :key="`${order.id}-${tag}`" size="small" effect="plain">{{ tag }}</el-tag>
                  </el-space>
                </el-descriptions-item>
              </el-descriptions>
            </section>

            <section class="drawer-block">
              <h3>{{ isHelpOrder ? '服务地址' : '路线信息' }}</h3>
              <div class="drawer-route-box">
                <template v-if="isHelpOrder">
                  <div class="route-line route-target">
                    <el-icon><Location /></el-icon>
                    <span>{{ order.deliveryLocationName || order.deliveryAddress || order.pickupAddress }}</span>
                  </div>
                </template>
                <template v-else>
                  <div class="route-line">
                    <el-icon><Location /></el-icon>
                    <span>{{ order.pickupLocationName || order.pickupAddress }}</span>
                  </div>
                  <div class="route-arrow">↓</div>
                  <div class="route-line route-target">
                    <el-icon><Location /></el-icon>
                    <span>{{ order.deliveryLocationName || order.deliveryAddress }}</span>
                  </div>
                </template>
              </div>
            </section>

            <section class="drawer-block">
              <h3>{{ isHelpOrder ? '诉求信息' : '物品信息' }}</h3>
              <el-descriptions :column="1" border>
                <el-descriptions-item :label="isHelpOrder ? '详细诉求' : '物品说明'">{{ order.itemDesc || '无' }}</el-descriptions-item>
                <el-descriptions-item label="备注">{{ order.remark || '无' }}</el-descriptions-item>
              </el-descriptions>
            </section>

            <section class="drawer-block detail-timeline-block">
              <h3>状态轨迹</h3>
              <OrderTimeline :logs="logs" :current-status="order.status" :order="order" />
              <div v-if="showQuickNotes" class="quick-note-panel">
                <p class="muted">快捷状态备注（会同步给学生）</p>
                <el-space wrap>
                  <el-button
                    v-for="note in quickNotes"
                    :key="note"
                    size="small"
                    type="primary"
                    plain
                    @click="emit('statusNote', order, note)"
                  >
                    {{ note }}
                  </el-button>
                </el-space>
              </div>
              <el-alert
                v-if="hasAbnormalNote && isRequester && canDispute(order)"
                class="drawer-hint"
                type="warning"
                :closable="false"
                :title="isHelpOrder ? '检测到异常沟通备注：若任务无法继续，可取消（未开始）或发起投诉（处理中/争议）。' : '检测到异常沟通备注：若任务无法继续，可取消（未取件）或发起投诉（已取件/争议）。'"
                show-icon
              />
            </section>
          </section>

          <section class="detail-column detail-column-map">
            <RunnerLocationMap :order="order" :current-user="currentUser" :active="modelValue" :external-nav-target="navTarget" @update:external-nav-target="navTarget = null" />

            <section class="drawer-block detail-media-block" v-if="attachments.length">
              <h3>图片凭证（{{ attachments.length }} 张）</h3>
              <el-button type="primary" plain @click="previewVisible = true">查看凭证图片</el-button>
              <el-dialog v-model="previewVisible" title="凭证图片" width="90%" top="5vh" destroy-on-close>
                <div style="display:flex;flex-wrap:wrap;gap:12px;justify-content:center">
                  <div v-for="item in attachments" :key="item.id">
                    <el-image
                      v-if="attachmentImageUrls[item.id]"
                      :src="attachmentImageUrls[item.id]"
                      :preview-src-list="attachmentPreviewUrls"
                      style="width:200px;height:200px;border-radius:8px"
                      fit="cover"
                    />
                    <div v-else style="width:200px;height:200px;border-radius:8px;display:grid;place-items:center;background:#f5f7fa;color:#909399">
                      <div style="text-align:center;line-height:1.5">
                        {{ attachmentLoadFailed[item.id] ? '图片加载失败' : '加载中...' }}
                        <br><el-button v-if="attachmentLoadFailed[item.id]" size="small" text type="primary" @click="loadAttachmentImages()">重试</el-button>
                      </div>
                    </div>
                    <div style="text-align:center;font-size:12px;color:#999;margin-top:4px">{{ item.fileName }}</div>
                  </div>
                </div>
              </el-dialog>
            </section>

            <section class="drawer-block" v-if="disputes.length">
              <el-button text type="warning" @click="showDisputes = !showDisputes">
                {{ showDisputes ? '收起投诉记录' : '查看投诉记录（' + disputes.length + ' 条）' }}
              </el-button>
              <el-table v-if="showDisputes" :data="disputes" stripe style="margin-top:8px">
                <el-table-column prop="reason" label="投诉原因" min-width="200" />
                <el-table-column prop="status" label="状态" width="100" />
                <el-table-column prop="adminResult" label="处理结果" min-width="260" />
              </el-table>
            </section>
          </section>

          <section class="detail-column detail-column-chat">
            <OrderChatPanel :order="order" :current-user="currentUser" :active="modelValue" />
            <OrderAddOnPanel :order="order" :current-user="currentUser" :active="modelValue" @changed="emit('collaborationChanged', order)" @navigate="(addr,lat,lng) => navTarget = { address: addr, latitude: lat, longitude: lng }" />
          </section>
        </div>

        <footer class="drawer-actions">
          <el-button v-if="(order.status === 'PENDING' && isRequester) || (order.status === 'ACCEPTED' && isRequester) || (order.status === 'ACCEPTED' && isRunner)" type="danger" plain :disabled="orderPending" @click="emit('cancel', order)">
            {{ order.status === 'ACCEPTED' && isRunner ? '取消接单' : '取消' }}
          </el-button>
          <el-button v-if="(order.status === 'ACCEPTED' || order.status === 'DISPUTED' || order.status === 'DISPUTE_RESOLVED') && isRunner" type="primary" :disabled="orderPending" @click="emit('pickup', order)">
            {{ isHelpOrder ? '开始处理' : '标记取件' }}
          </el-button>
          <el-button v-if="(order.status === 'PICKED_UP' || order.status === 'DISPUTED' || order.status === 'DISPUTE_RESOLVED') && isRunner" type="primary" :disabled="orderPending" @click="emit('deliver', order)">
            {{ isHelpOrder ? '标记完成' : '标记送达' }}
          </el-button>
          <el-button v-if="(order.status === 'DELIVERED' || order.status === 'DISPUTED' || order.status === 'DISPUTE_RESOLVED') && isRequester" type="success" :disabled="orderPending" @click="emit('complete', order)">确认完成</el-button>
          <el-button v-if="order.status === 'COMPLETED'" @click="emit('rate', order)">评价</el-button>
          <el-button v-if="canCurrentUserDispute" type="danger" plain @click="emit('dispute', order)">投诉</el-button>
          <el-button :icon="Tickets" @click="closeDrawer">关闭</el-button>
        </footer>
      </template>
    </div>
  </el-drawer>
</template>

<style scoped>
.detail-media-block {
  overflow: hidden;
}
.detail-media-block :deep(.el-space) {
  max-width: 100%;
}
.detail-column-map {
  min-width: 0;
  overflow: hidden;
}
.drawer-actions {
  margin-top: 16px;
  padding-top: 16px;
  border-top: 1px solid #ebeef5;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
</style>
