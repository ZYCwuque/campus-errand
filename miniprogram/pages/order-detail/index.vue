<template>
  <view class="detail-page">
    <view v-if="order" class="detail-content">
      <view class="order-header">
        <view class="header-top">
          <text class="order-no">{{ order.orderNo }}</text>
          <text class="status-tag" :class="'status-' + statusType(currentStatus, order, statusCtx)">{{ statusText(currentStatus, order, statusCtx) }}</text>
        </view>
        <text class="order-title">{{ order.title }}</text>
        <view v-if="isExpressOrder" class="express-notice">
          <text class="express-notice-title">⚡ 1对1急送</text>
          <text class="express-notice-text">跑腿员接单后需专心完成此单，完成前不能再接其他任务。</text>
        </view>
      </view>

      <view class="info-card">
        <view class="info-row address-row"><text class="info-label">取件地址</text><text class="info-value address-value">{{ order.pickupAddress }}</text></view>
        <view class="info-row address-row"><text class="info-label">送达地址</text><text class="info-value address-value">{{ order.deliveryAddress }}</text></view>
        <view class="info-row address-row"><text class="info-label">物品描述</text><text class="info-value address-value">{{ order.itemDesc || '无' }}</text></view>
        <view class="info-row"><text class="info-label">报酬</text><text class="info-value fee">{{ formatMoney(order.fee) }}</text></view>
        <view class="info-row"><text class="info-label">预计耗时</text><text class="info-value">{{ order.estimatedMinutes }} 分钟</text></view>
        <view v-if="addOnTotalFee > 0" class="info-row addon-total"><text class="info-label">加带后合计</text><text class="info-value fee">¥{{ Number(order.fee||0).toFixed(2) }}（含加带） / {{ Number(order.estimatedMinutes||0) }}分钟</text></view>
      </view>

      <view v-if="order.isTimeout === 1" class="timeout-card">
        <text class="timeout-title">订单已超时</text>
        <text class="timeout-text">{{ orderHint(order, statusCtx) }}</text>
      </view>

      <view class="quick-actions">
        <button v-if="canNavigate" class="mini-btn primary" @tap="navigateToAddress(order.pickupAddress, '取件地址', order.pickupLatitude, order.pickupLongitude)">导航到取件地址</button>
        <button v-if="canNavigate" class="mini-btn primary" @tap="navigateToAddress(order.deliveryAddress, '送达地址', order.deliveryLatitude, order.deliveryLongitude)">导航到送达地址</button>
      </view>

      <view v-if="navigationVisible" class="nav-card" :class="{fullscreen:navFullscreen}">
        <view class="nav-head">
          <view>
            <text class="card-title nav-title">{{ navigationTarget.title }}</text>
            <text class="nav-address" v-if="!navFullscreen">{{ navigationTarget.address }}</text>
          </view>
          <view class="nav-head-btns">
            <button class="nav-fs-btn" @tap="navFullscreen=!navFullscreen">{{ navFullscreen ? '缩小' : '全屏' }}</button>
            <button class="nav-close" @tap="closeNavigation">关闭</button>
          </view>
        </view>
        <map
          v-if="navigationTarget.latitude && navigationTarget.longitude"
          class="nav-map" :class="{full:navFullscreen}"
          :latitude="mapCenter.latitude"
          :longitude="mapCenter.longitude"
          :markers="navigationMarkers"
          :polyline="navigationPolyline"
          :scale="16"
          show-location
        />
        <view v-else class="nav-fallback">
          <text>该地址暂未匹配校园坐标，暂时无法生成路线。</text>
        </view>
        <view class="nav-actions">
          <text class="route-tip">{{ routeTip }}</text>
          <button class="mini-btn primary" @tap="navigationVisible=false">收起导航</button>
        </view>
      </view>

      <view v-if="showChatCard" class="chat-card">
        <text class="card-title">订单沟通</text>
        <view v-if="messages.length===0" class="chat-empty">暂无沟通记录</view>
        <view v-for="m in messages" :key="m.id" class="msg" :class="{mine:m.senderId===userId}">
          <text class="msg-text">{{m.content}}</text>
          <text class="msg-time">{{formatDate(m.createdAt)}}</text>
        </view>
        <view class="chat-input-row">
          <input v-model="messageText" class="chat-input" placeholder="输入沟通内容" />
          <button class="send-btn" @tap="sendChat">发送</button>
        </view>
      </view>

      <view v-if="showProofCard" class="proof-card">
        <view class="proof-head"><text class="card-title">送达凭证</text></view>
        <view v-if="attachments.length===0" class="chat-empty">暂无图片凭证</view>
        <view v-for="a in attachments" :key="a.id" class="proof-item">
          <view class="proof-meta">
            <text>{{proofLabel(a.type)}}：{{a.fileName}}</text>
            <text class="proof-time">{{formatDate(a.createdAt)}}</text>
          </view>
          <image v-if="attachmentImages[a.id]" class="proof-image" :src="attachmentImages[a.id]" mode="aspectFill" @tap="previewAttachment(a.id)" />
          <button v-else class="proof-load-btn" @tap="loadAttachmentImage(a)">查看图片</button>
        </view>
      </view>

      <!-- 顺路加带 -->
      <view v-if="showAddOnCard" class="addon-card">
        <text class="card-title">顺路加带</text>
        <view v-if="addOns.length===0&&!canCreateAddOn" class="chat-empty">接单后可发起加带请求</view>
        <view v-for="a in addOns" :key="a.id" class="addon-item" :class="'addon-'+a.status.toLowerCase()">
          <view class="addon-head"><text class="addon-title">{{a.title}}</text><text class="addon-status" :class="a.status==='PENDING'?'s-warning':a.status==='ACCEPTED'?'s-success':'s-info'">{{addOnStatusText(a.status)}}</text></view>
          <text class="addon-content">{{a.content}}</text>
          <view class="addon-route">
            <text class="addon-route-item" :class="{clickable:role==='RUNNER'&&!isAnyAddr(a.pickupAddress)}" @tap="!isAnyAddr(a.pickupAddress)&&role==='RUNNER'&&navigateToAddress(a.pickupAddress,'取件地址',a.pickupLatitude||order.pickupLatitude,a.pickupLongitude||order.pickupLongitude)">取：{{a.pickupAddress}}<text v-if="role==='RUNNER'&&!isAnyAddr(a.pickupAddress)"> ›</text></text>
            <text class="addon-route-item" :class="{clickable:role==='RUNNER'&&!isAnyAddr(a.deliveryAddress)}" @tap="!isAnyAddr(a.deliveryAddress)&&role==='RUNNER'&&navigateToAddress(a.deliveryAddress,'送达地址',a.deliveryLatitude||order.deliveryLatitude,a.deliveryLongitude||order.deliveryLongitude)">送：{{a.deliveryAddress}}<text v-if="role==='RUNNER'&&!isAnyAddr(a.deliveryAddress)"> ›</text></text>
          </view>
          <view class="addon-meta"><text>追加 ¥{{Number(a.extraFee||0).toFixed(2)}}</text><text>{{formatDate(a.createdAt)}}</text></view>
          <view v-if="a.status==='PENDING'" class="addon-actions">
            <view v-if="canHandleAddOn" class="addon-action-btns">
              <view class="addon-accept-btn" @tap="handleAddOn(a.id,'ACCEPTED')">
                <text class="addon-action-icon">✓</text>
                <view class="addon-action-info">
                  <text class="addon-action-title">接受加带</text>
                  <text class="addon-action-sub">收入 +¥{{Number(a.extraFee||0).toFixed(2)}}</text>
                </view>
              </view>
              <view class="addon-reject-btn" @tap="handleAddOn(a.id,'REJECTED')">
                <text class="addon-action-icon">✕</text>
                <text>拒绝</text>
              </view>
            </view>
            <view v-if="canCancelAddOn" class="addon-cancel-btn" @tap="handleAddOn(a.id,'CANCELED')">取消请求</view>
          </view>
        </view>
        <!-- 发起加带表单 -->
        <view v-if="canCreateAddOn" class="addon-form">
          <text class="addon-form-title">发起加带请求</text>

          <!-- 顺路模式切换 -->
          <view class="addon-switch-row">
            <text class="addon-switch-label">顺路方式</text>
            <view class="addon-switch">
              <view class="addon-switch-opt" :class="{active:addOnMatchMode==='pickup'}" @tap.stop="addOnMatchMode='pickup'">
                <text>取件地址固定</text>
                <text class="addon-switch-hint">{{order.pickupAddress}}</text>
              </view>
              <view class="addon-switch-opt" :class="{active:addOnMatchMode==='delivery'}" @tap.stop="addOnMatchMode='delivery'">
                <text>送达地址固定</text>
                <text class="addon-switch-hint">{{order.deliveryAddress}}</text>
              </view>
            </view>
          </view>

          <!-- 固定地址（锁定的） -->
          <view class="addon-addr-section">
            <view class="addon-addr-label-row">
              <text class="addon-addr-label">{{addOnMatchMode==='pickup'?'取件地址（与主订单相同）':'取件地址（自由选择）'}}</text>
            </view>
            <view v-if="addOnMatchMode==='pickup'" class="addon-addr-row locked">
              <view class="addon-addr-dot pickup">取</view>
              <text class="addon-addr-text">{{order.pickupAddress}}</text>
            </view>
            <view v-else class="addon-addr-row free">
              <view v-if="addOnPickupMode==='any'" class="addon-free-picked">
                <text class="addon-addr-text any">🤝 由跑腿员自行选择</text>
              </view>
              <view v-else class="addon-free-picked">
                <text class="addon-addr-text">{{addOnPickupAddr||'未选择'}}</text>
              </view>
              <view class="addon-free-btns">
                <view class="addon-free-btn" :class="{active:addOnPickupMode==='any'}" @tap.stop="setAddOnFreeMode('pickup','any')">随便</view>
                <view class="addon-free-btn map" :class="{active:addOnPickupMode==='map'}" @tap.stop="addOnMapPick('pickup')">地图选址</view>
              </view>
            </view>
          </view>

          <!-- 自由地址（可选的） -->
          <view class="addon-addr-section">
            <view class="addon-addr-label-row">
              <text class="addon-addr-label">{{addOnMatchMode==='delivery'?'送达地址（与主订单相同）':'送达地址（自由选择）'}}</text>
            </view>
            <view v-if="addOnMatchMode==='delivery'" class="addon-addr-row locked">
              <view class="addon-addr-dot delivery">送</view>
              <text class="addon-addr-text">{{order.deliveryAddress}}</text>
            </view>
            <view v-else class="addon-addr-row free">
              <view v-if="addOnDeliveryMode==='any'" class="addon-free-picked">
                <text class="addon-addr-text any">🤝 由跑腿员自行选择</text>
              </view>
              <view v-else class="addon-free-picked">
                <text class="addon-addr-text">{{addOnDeliveryAddr||'未选择'}}</text>
              </view>
              <view class="addon-free-btns">
                <view class="addon-free-btn" :class="{active:addOnDeliveryMode==='any'}" @tap.stop="setAddOnFreeMode('delivery','any')">随便</view>
                <view class="addon-free-btn map" :class="{active:addOnDeliveryMode==='map'}" @tap.stop="addOnMapPick('delivery')">地图选址</view>
              </view>
            </view>
          </view>

          <input v-model="addOnForm.title" class="addon-input" placeholder="例如：同一食堂再带一杯奶茶" />
          <textarea v-model="addOnForm.content" class="addon-textarea" placeholder="写清楚要加带什么、规格数量和注意事项" />
          <button class="mini-btn primary" :loading="addOnSubmitting" @tap="submitAddOn">发送加带请求</button>
        </view>
      </view>

      <view v-if="currentStatus === 'COMPLETED'" class="rating-card">
        <text class="card-title">订单评价</text>
        <view v-if="ratings.length===0" class="chat-empty">暂无评价</view>
        <view v-for="r in ratings" :key="r.id" class="rating-item">
          <text class="rating-stars">{{'★'.repeat(r.score)}}{{'☆'.repeat(5-r.score)}}</text>
          <text class="rating-content">{{r.content || '用户未填写文字评价'}}</text>
        </view>
        <button v-if="canRate" class="mini-btn primary" @tap="showRating = true">评价跑腿员</button>
      </view>

      <view v-if="logs.length > 0" class="timeline-card">
        <text class="card-title">状态时间线</text>
        <view v-for="log in logs" :key="log.id" class="timeline-item">
          <view class="timeline-dot"></view>
          <view class="timeline-content">
            <text class="timeline-status">{{ log.remark || statusText(log.toStatus, order, statusCtx) }}</text>
            <text class="timeline-time">{{ formatDate(log.createTime) }}</text>
          </view>
        </view>
      </view>

      <view v-if="role === 'ADMIN' && currentStatus === 'DISPUTED'" class="admin-dispute-card">
        <text class="card-title">投诉处理</text>
        <view v-if="orderDispute" class="dispute-info">
          <text class="dispute-line">投诉原因：{{ orderDispute.reason }}</text>
          <text class="dispute-line">发起人：{{ orderDispute.initiatorId === order.requesterId ? (requesterName||'学生') : (runnerName||'跑腿员') }}</text>
        </view>
        <view v-else class="chat-empty">正在加载投诉信息...</view>
        <view class="preset-row">
          <text class="preset danger" @tap="disputeResult='投诉成功：跑腿员责任，扣信用分'">投诉成功</text>
          <text class="preset" @tap="disputeResult='投诉不成立：双方继续沟通'">投诉不成立</text>
          <text class="preset warn" @tap="disputeResult='恶意投诉：信息不实，扣发起人信用分'">恶意投诉</text>
        </view>
        <textarea v-model="disputeResult" class="admin-dispute-input" placeholder="请输入处理结果" />
        <button class="action-btn primary full" @tap="doResolveDispute">确认处理投诉</button>
      </view>

      <view class="actions">
        <button v-if="currentStatus === 'PENDING' && role === 'RUNNER'" class="action-btn primary" @tap="doAccept">接单</button>
        <button v-if="currentStatus === 'PENDING' && role === 'STUDENT'" class="action-btn danger" @tap="doCancel">取消订单</button>
        <button v-if="(currentStatus === 'PENDING' || currentStatus === 'ACCEPTED') && role === 'ADMIN'" class="action-btn danger" @tap="doCancel">管理员取消</button>
        <button v-if="currentStatus === 'ACCEPTED' && role === 'RUNNER'" class="action-btn danger" @tap="doRunnerCancel">取消接单</button>
        <button v-if="effectiveStatus === 'ACCEPTED' && role === 'RUNNER'" class="action-btn primary" @tap="doPickup">{{ pickupActionText }}</button>
        <button v-if="effectiveStatus === 'PICKED_UP' && role === 'RUNNER'" class="action-btn primary" @tap="doDeliver">{{ deliverActionText }}</button>
        <button v-if="effectiveStatus === 'DELIVERED' && role === 'STUDENT'" class="action-btn success" @tap="doComplete">确认完成</button>
        <button v-if="canRate" class="action-btn success" @tap="showRating = true">评价跑腿员</button>
        <button v-if="canDispute(order) && role === 'STUDENT'" class="action-btn warn" @tap="showDispute = true">投诉</button>
        <button v-if="canAppeal" class="action-btn primary" @tap="showAppeal = true">申诉</button>
        <view v-if="role === 'ADMIN' && order" class="admin-notes">
          <text class="admin-note-title">管理员备注</text>
          <text class="admin-note-text">订单号：{{order.orderNo}}</text>
          <text class="admin-note-text">发布者：{{requesterName||'加载中...'}}（{{requesterPhone||'无手机号'}}）</text>
          <text class="admin-note-text">跑腿员：{{runnerName||(order.runnerId?'加载中...':'未接单')}}（{{runnerPhone||'无手机号'}}）</text>
        </view>
      </view>

      <view v-if="showDispute" class="modal-mask" @tap="showDispute = false">
        <view class="modal-box" @tap.stop>
          <text class="modal-title">提交投诉</text>
          <textarea v-model="disputeReason" class="modal-textarea" placeholder="请描述投诉原因" />
          <view class="dispute-proof-row">
            <view v-if="disputeImagePath" class="dispute-proof-preview" @tap="previewDisputeImage">
              <image :src="disputeImagePath" mode="aspectFill" />
            </view>
            <view v-else class="dispute-proof-upload" @tap="chooseDisputeImage">上传证据图片</view>
            <text v-if="disputeImagePath" class="dispute-proof-del" @tap="removeDisputeImage">删除</text>
          </view>
          <view class="modal-btns">
            <button class="btn-cancel" @tap="showDispute = false">取消</button>
            <button class="btn-confirm" @tap="doDispute">提交</button>
          </view>
        </view>
      </view>

      <view v-if="showAppeal" class="modal-mask" @tap="showAppeal = false">
        <view class="modal-box" @tap.stop>
          <text class="modal-title">提交申诉</text>
          <textarea v-model="appealReason" class="modal-textarea" placeholder="请描述你的申诉理由和证据" />
          <view class="modal-btns">
            <button class="btn-cancel" @tap="showAppeal = false">取消</button>
            <button class="btn-confirm" @tap="doAppeal">提交申诉</button>
          </view>
        </view>
      </view>

      <view v-if="showCancelModal" class="modal-mask" @tap="showCancelModal = false">
        <view class="modal-box" @tap.stop>
          <text class="modal-title">{{role === 'RUNNER' ? '取消接单' : '取消订单'}}</text>
          <textarea v-model="cancelRemark" class="modal-textarea" :placeholder="role === 'RUNNER' ? '请填写取消接单原因' : '请填写取消原因'" />
          <view class="modal-btns">
            <button class="btn-cancel" @tap="showCancelModal = false">返回</button>
            <button class="btn-confirm" style="background:#FF6B6B;color:#FFF" @tap="confirmCancel">确认取消</button>
          </view>
        </view>
      </view>

      <view v-if="showRating" class="modal-mask" @tap="showRating = false">
        <view class="modal-box" @tap.stop>
          <text class="modal-title">评价跑腿员</text>
          <view class="star-row">
            <text v-for="s in [1,2,3,4,5]" :key="s" class="star" :class="{active:s<=ratingScore}" @tap="ratingScore=s">★</text>
          </view>
          <textarea v-model="ratingContent" class="modal-textarea" placeholder="写下本次服务感受（选填）" />
          <view class="modal-btns">
            <button class="btn-cancel" @tap="showRating = false">取消</button>
            <button class="btn-confirm" @tap="submitRating">提交评价</button>
          </view>
        </view>
      </view>
    </view>
    <view v-else class="loading"><text>加载中...</text></view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref, reactive, watch, onMounted } from 'vue'
import { fetchOrderDetail, fetchOrderStatusLogs, acceptOrder, cancelOrder, pickupOrder, deliverOrder, completeOrder, disputeOrder, fetchOrderDisputes, fetchOrderMessages, sendOrderMessage, readOrderMessages, uploadOrderAttachment, fetchOrderAttachments, downloadOrderAttachment, rateOrder, fetchOrderRatings, resolveDispute, fetchBicyclingRoute, fetchOrderAddOns, createOrderAddOn, handleOrderAddOn, fetchUser } from '../../api/index'
import type { Dispute, ErrandOrder, OrderAddOnRequest, OrderAttachment, OrderMessage, OrderStatusLog, Rating } from '../../api/types'
import { statusText, statusType, canDispute, orderHint, isHelpLikeOrder } from '../../utils/orderStatus'
import { formatMoney, formatDate } from '../../utils/format'
import { calculateRouteRewardEstimate, estimateRouteDurationMinutes } from '../../utils/routeRewardEstimate'

const order = ref<ErrandOrder | null>(null)
const logs = ref<OrderStatusLog[]>([])
const messages = ref<OrderMessage[]>([])
const attachments = ref<OrderAttachment[]>([])
const attachmentImages = ref<Record<number, string>>({})
const ratings = ref<Rating[]>([])
const orderDispute = ref<Dispute | null>(null)
const messageText = ref('')
const role = ref('')
const userId = ref(0)
const showDispute = ref(false)
const disputeReason = ref('')
const disputeImagePath = ref('')
const showAppeal = ref(false)
const appealReason = ref('')
const requesterName = ref(''); const runnerName = ref(''); const requesterPhone = ref(''); const runnerPhone = ref('')
const showCancelModal = ref(false)
const cancelRemark = ref('')
const showRating = ref(false)
const ratingScore = ref(5)
const ratingContent = ref('')
const disputeResult = ref('')
const navigationVisible = ref(false)
const navFullscreen = ref(false)
function closeNavigation(){ navigationVisible.value = false; navFullscreen.value = false }
const navigationTarget = ref({ title: '导航地址', address: '', latitude: 0, longitude: 0 })
const currentLocation = ref({ latitude: 0, longitude: 0 })
const plannedRoute = ref<Array<{ latitude: number; longitude: number }>>([])
const routeTip = ref('正在获取当前位置...')
const statusCtx: { currentUserId: number } = { currentUserId: 0 }
const statusRank: Record<string, number> = { PENDING: 1, ACCEPTED: 2, PICKED_UP: 3, DELIVERED: 4, COMPLETED: 5, CANCELED: 5, DISPUTED: 6, DISPUTE_RESOLVED: 7 }
const campusLocations = [
  { key: '南区学生宿舍1栋', latitude: 28.7446, longitude: 115.8622 },
  { key: '南区学生宿舍2栋', latitude: 28.7445, longitude: 115.8620 },
  { key: '南区学生宿舍3栋', latitude: 28.7443, longitude: 115.8619 },
  { key: '南区学生宿舍4栋', latitude: 28.7441, longitude: 115.8618 },
  { key: '南区学生宿舍5栋', latitude: 28.7438, longitude: 115.8616 },
  { key: '南区学生宿舍6栋', latitude: 28.7436, longitude: 115.8617 },
  { key: '南区学生宿舍7栋', latitude: 28.7435, longitude: 115.8619 },
  { key: '南区学生宿舍8栋', latitude: 28.7437, longitude: 115.8621 },
  { key: '南区学生宿舍9栋', latitude: 28.7438, longitude: 115.8623 },
  { key: '南区学生宿舍10栋', latitude: 28.7439, longitude: 115.8625 },
  { key: '南区学生宿舍11栋', latitude: 28.7441, longitude: 115.8626 },
  { key: '南区学生宿舍12栋', latitude: 28.7442, longitude: 115.8625 },
  { key: '南区学生宿舍13栋', latitude: 28.7441, longitude: 115.8624 },
  { key: '南区学生宿舍14栋', latitude: 28.7440, longitude: 115.8624 },
  { key: '南区学生宿舍15栋', latitude: 28.7437, longitude: 115.8622 },
  { key: '北区学生宿舍1栋', latitude: 28.7480, longitude: 115.8590 },
  { key: '北区学生宿舍2栋', latitude: 28.7481, longitude: 115.8588 },
  { key: '北区学生宿舍3栋', latitude: 28.7482, longitude: 115.8586 },
  { key: '北区学生宿舍4栋', latitude: 28.7483, longitude: 115.8585 },
  { key: '北区学生宿舍5栋', latitude: 28.7484, longitude: 115.8585 },
  { key: '北区学生宿舍6栋', latitude: 28.7485, longitude: 115.8586 },
  { key: '北区学生宿舍12栋', latitude: 28.7486, longitude: 115.8587 },
  { key: '华东交通大学图书馆', latitude: 28.7465, longitude: 115.8602 },
  { key: '华东交通大学南区体育馆', latitude: 28.7428, longitude: 115.8611 },
  { key: '华东交通大学行政楼', latitude: 28.7469, longitude: 115.8600 },
  { key: '大学生活动中心', latitude: 28.7454, longitude: 115.8608 },
  { key: '学生食堂一楼', latitude: 28.7451, longitude: 115.8612 },
  { key: '学生食堂二楼', latitude: 28.7451, longitude: 115.8612 },
  { key: '北区快递驿站', latitude: 28.7482, longitude: 115.8593 },
  { key: '南区快递柜', latitude: 28.7439, longitude: 115.8620 },
  { key: '第一教学楼', latitude: 28.7458, longitude: 115.8598 },
  { key: '第二教学楼', latitude: 28.7462, longitude: 115.8593 },
  { key: '第三教学楼', latitude: 28.7459, longitude: 115.8589 },
  { key: '第四教学楼', latitude: 28.7455, longitude: 115.8590 },
  { key: '校医院', latitude: 28.7474, longitude: 115.8588 },
  { key: '华东交通大学南区大门', latitude: 28.7419, longitude: 115.8610 },
  { key: '华东交通大学北区大门', latitude: 28.7500, longitude: 115.8585 },
  { key: '华东交通大学东门', latitude: 28.7456, longitude: 115.8632 },
  { key: '南区操场', latitude: 28.7425, longitude: 115.8604 },
  { key: '北区运动场', latitude: 28.7489, longitude: 115.8595 },
  { key: '工程训练中心', latitude: 28.7468, longitude: 115.8588 },
  { key: '软件学院', latitude: 28.7463, longitude: 115.8588 },
  { key: '经济管理学院', latitude: 28.7460, longitude: 115.8607 },
  { key: '南昌市青山湖区人民政府', latitude: 28.6817, longitude: 115.9474, offCampus: true },
]
const roadNodes = [
  { id: 'south_gate', latitude: 28.7419, longitude: 115.8610 },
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
  { id: 'south_locker', latitude: 28.7439, longitude: 115.8620 },
]
const roadEdges = [
  ['south_gate', 'gym'], ['gym', 'south_dorm'], ['south_dorm', 'south_axis'], ['south_axis', 'library'],
  ['library', 'north_axis'], ['north_axis', 'north_express'], ['north_express', 'north_dorm'],
  ['south_axis', 'teaching_one'], ['teaching_one', 'teaching_two'], ['teaching_two', 'north_axis'],
  ['north_axis', 'hospital'], ['gym', 'south_locker'], ['south_locker', 'south_dorm'],
]

const showProofCard = computed(() => {
  if (!order.value) return false
  if (role.value === 'STUDENT') return true
  if (role.value === 'RUNNER') return attachments.value.length > 0
  return role.value === 'ADMIN' && attachments.value.length > 0
})
const currentStatus = computed(() => {
  return order.value?.status || ''
})
/** 投诉状态下推导订单被投诉前的实际状态，用于决定显示哪些操作按钮 */
const effectiveStatus = computed(() => {
  if (currentStatus.value !== 'DISPUTED' && currentStatus.value !== 'DISPUTE_RESOLVED') return currentStatus.value
  const disputeLog = logs.value.find(log => log.toStatus === 'DISPUTED')
  return disputeLog?.fromStatus || currentStatus.value
})
const isExpressOrder = computed(() => Boolean(order.value && (order.value.type === 'EXPRESS' || order.value.isUrgent === 1)))
const isHelpOrder = computed(() => isHelpLikeOrder(order.value))
const pickupActionText = computed(() => isHelpOrder.value ? '开始处理' : '确认取件')
const deliverActionText = computed(() => isHelpOrder.value ? '标记完成' : '标记送达')
const pickupProofType = computed(() => 'PICKUP_PROOF' as const)
const deliverProofType = computed(() => 'DELIVERY_PROOF' as const)
const pickupSuccessText = computed(() => isHelpOrder.value ? '已开始处理' : '已取件')
const deliverSuccessText = computed(() => isHelpOrder.value ? '服务已完成' : '已送达')
const showChatCard = computed(() => Boolean(order.value && (role.value === 'ADMIN' || role.value === 'RUNNER' || order.value.runnerId || currentStatus.value !== 'PENDING')))
const canNavigate = computed(() => role.value === 'RUNNER' && ['ACCEPTED', 'PICKED_UP'].includes(currentStatus.value))
const hasRated = computed(() => ratings.value.some((item) => item.fromUserId === userId.value))
const canRate = computed(() => Boolean(order.value && role.value === 'STUDENT' && currentStatus.value === 'COMPLETED' && order.value.runnerId && !hasRated.value))
const canAppeal = computed(() => Boolean(order.value && role.value === 'RUNNER' && currentStatus.value === 'DISPUTED' && orderDispute.value && orderDispute.value.initiatorId !== userId.value))
// ---- 顺路加带 ----
const addOns = ref<OrderAddOnRequest[]>([])
const addOnSubmitting = ref(false)
const addOnForm = reactive({ title: '', content: '', extraFee: 2 })
const addOnMatchMode = ref<'pickup'|'delivery'>('delivery')
const addOnPickupMode = ref<'any'|'map'>('map')
const addOnDeliveryMode = ref<'any'|'map'>('map')
const addOnPickupAddr = ref('')
const addOnDeliveryAddr = ref('')
const addOnPickupPoint = ref<{latitude:number;longitude:number}|null>(null)
const addOnDeliveryPoint = ref<{latitude:number;longitude:number}|null>(null)
const addOnEstimatedFee = ref(0)
const addOnEstimatedMinutes = ref(0)
const addOnActiveStatuses = ['ACCEPTED', 'PICKED_UP']
const acceptedAddOns = computed(() => addOns.value.filter(a => a.status === 'ACCEPTED'))
const addOnTotalFee = computed(() => acceptedAddOns.value.reduce((s, a) => s + Number(a.extraFee || 0), 0))
const addOnTotalMinutes = computed(() => 0) // 加带不额外增加耗时预估
const canCreateAddOn = computed(() => Boolean(order.value && role.value === 'STUDENT' && order.value.runnerId && addOnActiveStatuses.includes(currentStatus.value)))
const canHandleAddOn = computed(() => Boolean(order.value && role.value === 'RUNNER' && addOnActiveStatuses.includes(currentStatus.value)))
const canCancelAddOn = computed(() => role.value === 'STUDENT')
const showAddOnCard = computed(() => Boolean(order.value && order.value.runnerId && (['ACCEPTED','PICKED_UP','DELIVERED','COMPLETED','DISPUTED','DISPUTE_RESOLVED'].includes(currentStatus.value)) && (addOns.value.length > 0 || canCreateAddOn.value)))
function addOnStatusText(s: string) { const m: Record<string,string> = { PENDING:'待处理', ACCEPTED:'已接受', REJECTED:'已拒绝', CANCELED:'已取消' }; return m[s] || s }
async function loadAddOns() { if (!order.value) return; try { addOns.value = await fetchOrderAddOns(order.value.id) } catch (e) {} }
function addOnCurrentPickup(){
  if(addOnMatchMode.value==='pickup') return order.value?.pickupAddress||''
  return addOnPickupMode.value==='any' ? '由跑腿员自行选择' : addOnPickupAddr.value
}
function addOnCurrentDelivery(){
  if(addOnMatchMode.value==='delivery') return order.value?.deliveryAddress||''
  return addOnDeliveryMode.value==='any' ? '由跑腿员自行选择' : addOnDeliveryAddr.value
}
function addOnPickupLatLng(){
  if(addOnMatchMode.value==='pickup') return {latitude:order.value?.pickupLatitude,longitude:order.value?.pickupLongitude}
  if(addOnPickupMode.value==='any') return addOnAnyLatLng()
  return addOnPickupPoint.value?.latitude&&addOnPickupPoint.value?.longitude?addOnPickupPoint.value:null
}
function addOnDeliveryLatLng(){
  if(addOnMatchMode.value==='delivery') return {latitude:order.value?.deliveryLatitude,longitude:order.value?.deliveryLongitude}
  if(addOnDeliveryMode.value==='any') return addOnAnyLatLng()
  return addOnDeliveryPoint.value?.latitude&&addOnDeliveryPoint.value?.longitude?addOnDeliveryPoint.value:null
}
function addOnAnyLatLng(){
  const lat = order.value?.pickupLatitude || order.value?.deliveryLatitude
  const lng = order.value?.pickupLongitude || order.value?.deliveryLongitude
  return lat&&lng ? {latitude:lat,longitude:lng} : null
}
function setAddOnFreeMode(target:'pickup'|'delivery', mode:'any'|'map'){
  if(target==='pickup') addOnPickupMode.value=mode
  else addOnDeliveryMode.value=mode
  if(mode==='map') estimateAddOnFee()
  else { addOnEstimatedFee.value=0;addOnEstimatedMinutes.value=0 }
}
function isAnyAddr(addr: string) { return addr === '由跑腿员自行选择' }
async function addOnMapPick(target:'pickup'|'delivery'){
  const center = await getCurrentPosition()
  uni.chooseLocation({ latitude:center.latitude, longitude:center.longitude,
    success:(res)=>{
      const addr=[res.name,res.address].filter(Boolean).join(' ').trim()
      if(!addr){uni.showToast({title:'未获取到地址',icon:'none'});return}
      const pt={latitude:Number(res.latitude||0),longitude:Number(res.longitude||0)}
      if(target==='pickup'){
        addOnPickupAddr.value=addr
        addOnPickupPoint.value=pt.latitude&&pt.longitude?pt:null
        addOnPickupMode.value='map'
      }else{
        addOnDeliveryAddr.value=addr
        addOnDeliveryPoint.value=pt.latitude&&pt.longitude?pt:null
        addOnDeliveryMode.value='map'
      }
      uni.showToast({title:'选址成功',icon:'success'})
      estimateAddOnFee()
    },
    fail:(err:any)=>{if(String(err?.errMsg||'').includes('cancel'))return;uni.showToast({title:'地图选址失败，请检查定位权限',icon:'none'})}
  })
}
async function estimateAddOnFee(){
  const pickupAddr=addOnCurrentPickup();const deliveryAddr=addOnCurrentDelivery()
  if(!pickupAddr||!deliveryAddr){addOnEstimatedFee.value=0;addOnEstimatedMinutes.value=0;return}
  const pickupLl=addOnPickupLatLng();const deliveryLl=addOnDeliveryLatLng()
  if(!pickupLl||!deliveryLl)return
  try{
    const route=await fetchBicyclingRoute({originLat:pickupLl.latitude,originLng:pickupLl.longitude,destinationLat:deliveryLl.latitude,destinationLng:deliveryLl.longitude})
    const dist=Number(route?.distanceMeters||0)
    const dur=Math.ceil(Number(route?.durationSeconds||0)/60)||estimateRouteDurationMinutes(dist)
    const est=calculateRouteRewardEstimate({taskType:order.value?.type||'SEND',routeDistanceMeters:dist,routeDurationMinutes:dur,isUrgent:order.value?.isUrgent||0})
    addOnEstimatedFee.value=est.suggestedReward;addOnEstimatedMinutes.value=est.estimatedMinutes;addOnForm.extraFee=est.suggestedReward
  }catch(e){}
}
// 输入地址后自动估算
watch([addOnPickupAddr,addOnDeliveryAddr,addOnMatchMode],()=>{setTimeout(()=>estimateAddOnFee(),300)})
async function submitAddOn() {
  const pickupAddr=addOnCurrentPickup();const deliveryAddr=addOnCurrentDelivery()
  if(!order.value||!addOnForm.title.trim()||!addOnForm.content.trim()||!pickupAddr||!deliveryAddr){uni.showToast({title:'请填写完整信息',icon:'none'});return}
  const pLl=addOnPickupLatLng();const dLl=addOnDeliveryLatLng()
  if(!pLl||!dLl){uni.showToast({title:'请通过地图选址确保两个地址都能导航',icon:'none'});return}
  addOnSubmitting.value=true
  try{
    await createOrderAddOn(order.value.id,{
      title:addOnForm.title.trim(),content:addOnForm.content.trim(),
      pickupAddress:pickupAddr,pickupLatitude:pLl.latitude,pickupLongitude:pLl.longitude,
      deliveryAddress:deliveryAddr,deliveryLatitude:dLl.latitude,deliveryLongitude:dLl.longitude,
      extraFee:addOnEstimatedFee.value||addOnForm.extraFee||2,flexibleRoute:true
    })
    addOnForm.title='';addOnForm.content='';addOnForm.extraFee=2;addOnPickupAddr.value='';addOnDeliveryAddr.value='';addOnEstimatedFee.value=0;addOnEstimatedMinutes.value=0
    uni.showToast({title:'加带请求已发送',icon:'success'});loadAddOns()
  }catch(e:any){uni.showToast({title:e.message||'发送失败',icon:'error'})}
  finally{addOnSubmitting.value=false}
}
async function handleAddOn(addOnId:number,action:'ACCEPTED'|'REJECTED'|'CANCELED'){
  if(!order.value)return
  try{await handleOrderAddOn(order.value.id,addOnId,action);uni.showToast({title:action==='ACCEPTED'?'已接受':action==='REJECTED'?'已拒绝':'已取消',icon:'success'});loadAddOns();load()}catch(e:any){uni.showToast({title:e.message||'操作失败',icon:'error'})}
}
const mapCenter = computed(() => {
  if (currentLocation.value.latitude && currentLocation.value.longitude) return currentLocation.value
  return { latitude: navigationTarget.value.latitude, longitude: navigationTarget.value.longitude }
})
const navigationMarkers = computed(() => {
  if (!navigationTarget.value.latitude || !navigationTarget.value.longitude) return []
  const markers = []
  if (currentLocation.value.latitude && currentLocation.value.longitude) {
    markers.push({ id: 1, latitude: currentLocation.value.latitude, longitude: currentLocation.value.longitude, title: '当前位置', width: 26, height: 26, callout: { content: '当前位置', color: '#333333', fontSize: 12, borderRadius: 6, bgColor: '#FFFFFF', padding: 8, display: 'ALWAYS' } })
  }
  markers.push({ id: 2, latitude: navigationTarget.value.latitude, longitude: navigationTarget.value.longitude, title: navigationTarget.value.title, width: 28, height: 28, callout: { content: navigationTarget.value.address, color: '#333333', fontSize: 12, borderRadius: 6, bgColor: '#FFFFFF', padding: 8, display: 'ALWAYS' } })
  return markers
})
const navigationPolyline = computed(() => {
  if (plannedRoute.value.length < 2) return []
  return [{
    points: plannedRoute.value,
    color: '#1677FF',
    width: 6,
    arrowLine: true,
    borderColor: '#FFFFFF',
    borderWidth: 2,
  }]
})

function mergeCachedOrder(nextOrder: ErrandOrder) {
  const raw = uni.getStorageSync('lastOrderUpdate')
  if (!raw) return nextOrder
  try {
    const cached = JSON.parse(raw)
    const cachedOrder = cached?.order
    if (!cachedOrder || cachedOrder.id !== nextOrder.id || Date.now() > cached.expiresAt) return nextOrder
    return { ...nextOrder, ...cachedOrder }
  } catch (e) {
    return nextOrder
  }
}

async function load() {
  const pages = getCurrentPages()
  const page = pages[pages.length - 1]
  const id = Number((page as any).options?.id)
  if (!id) { uni.showToast({ title: '订单不存在', icon: 'error' }); return }
  try {
    order.value = mergeCachedOrder(await fetchOrderDetail(id))
    const cached = uni.getStorageSync('currentUser')
    if (cached) { const user = JSON.parse(cached); role.value = user.role || ''; userId.value = user.id || 0; statusCtx.currentUserId = user.id || 0 }
    logs.value = await fetchOrderStatusLogs(id)
    const localMessages = loadLocalMessages(id)
    try {
      const page = await fetchOrderMessages(id, { page: 1, size: 50 })
      messages.value = mergeMessages(page.records || [], localMessages)
      await readOrderMessages(id)
    } catch (e) {
      messages.value = localMessages
    }
    try {
      attachments.value = await fetchOrderAttachments(id)
      await loadAttachmentImages()
    } catch (e) {}
    try { ratings.value = await fetchOrderRatings(id) } catch (e) { ratings.value = [] }
    try { await loadAddOns() } catch (e) {}
    if (role.value === 'ADMIN' && order.value) {
      try { const r = await fetchUser(order.value.requesterId); requesterName.value = r.nickname || r.username; requesterPhone.value = r.phone || '' } catch (e) {}
      if (order.value.runnerId) { try { const rn = await fetchUser(order.value.runnerId); runnerName.value = rn.nickname || rn.username; runnerPhone.value = rn.phone || '' } catch (e) {} }
    }
    await loadOrderDispute()
  } catch (e: any) { uni.showToast({ title: e.message || '加载失败', icon: 'error' }) }
}

async function loadOrderDispute() {
  if ((role.value !== 'ADMIN' && role.value !== 'RUNNER') || currentStatus.value !== 'DISPUTED' || !order.value) {
    orderDispute.value = null
    return
  }
  try {
    const list = await fetchOrderDisputes(order.value.id)
    orderDispute.value = list.find((item: Dispute) => item.orderId === order.value?.id && item.status !== 'RESOLVED') || null
  } catch (e) {
    orderDispute.value = null
  }
}

function localMessageKey(orderId: number) {
  return `orderLocalMessages:${orderId}`
}

function loadLocalMessages(orderId: number): OrderMessage[] {
  const raw = uni.getStorageSync(localMessageKey(orderId))
  if (!raw) return []
  try { return JSON.parse(raw) || [] } catch { return [] }
}

function saveLocalMessage(message: OrderMessage) {
  const list = loadLocalMessages(message.orderId)
  if (!list.some((item) => item.id === message.id)) list.push(message)
  uni.setStorageSync(localMessageKey(message.orderId), JSON.stringify(list))
}

function mergeMessages(serverMessages: OrderMessage[], localMessages: OrderMessage[]) {
  const map = new Map<number, OrderMessage>()
  ;[...serverMessages, ...localMessages].forEach((message) => map.set(message.id, message))
  return Array.from(map.values()).sort((a, b) => String(a.createdAt).localeCompare(String(b.createdAt)))
}

function receiverId() {
  if (!order.value) return 0
  if (role.value === 'RUNNER') return order.value.requesterId
  if (role.value === 'STUDENT') return order.value.runnerId || 0
  return order.value.runnerId || order.value.requesterId
}

async function sendChat() {
  if (!order.value || !messageText.value.trim()) { uni.showToast({ title: '请输入消息内容', icon: 'none' }); return }
  const to = receiverId()
  if (!to) { uni.showToast({ title: '订单接单后才能沟通', icon: 'none' }); return }
  const content = messageText.value.trim()
  const localMessage: OrderMessage = { id: Date.now(), orderId: order.value.id, senderId: userId.value, receiverId: to, content, messageType: 'TEXT', isRead: 1, createdAt: new Date().toISOString() }
  messages.value.push(localMessage)
  saveLocalMessage(localMessage)
  messageText.value = ''
  try {
    const msg = await sendOrderMessage(order.value.id, { receiverId: to, content, messageType: 'TEXT' })
    messages.value = mergeMessages([msg], messages.value.filter((item) => item.id !== localMessage.id))
  } catch (e: any) {
    uni.showToast({ title: '消息已本地保存，网络恢复后请刷新确认', icon: 'none' })
  }
}

function copyAddress(address: string) {
  uni.setClipboardData({ data: address, success: () => uni.showToast({ title: '地址已复制', icon: 'success' }) })
}

function findCampusLocation(address: string) {
  const text = normalizeAddress(address)
  const dormFallback = dormAreaFallback(text)
  if (dormFallback) return dormFallback
  return campusLocations.find((loc) => {
    const key = normalizeAddress(loc.key)
    return text.includes(key) || key.includes(text) || locationAliases(loc.key).some((alias) => text.includes(alias))
  })
}

function normalizeAddress(value: string) {
  return String(value || '').replace(/[^\u4e00-\u9fa5a-zA-Z0-9]/g, '').toLowerCase()
}

function dormAreaFallback(text: string) {
  if (!text) return undefined
  const southDormMatch = text.match(/(?:南区|华东交通大学南区|双港东大街808号华东交大南区).*?(?:学生宿舍)?([0-9一二三四五六七八九十]+)栋/)
  if (southDormMatch) {
    const key = normalizeAddress(`南区学生宿舍${southDormMatch[1]}栋`)
    const exact = campusLocations.find((loc) => normalizeAddress(loc.key) === key)
    return exact || { key: `南区学生宿舍${southDormMatch[1]}栋`, latitude: 28.7440, longitude: 115.8620 }
  }
  const northDormMatch = text.match(/(?:北区|华东交通大学北区).*?(?:学生宿舍)?([0-9一二三四五六七八九十]+)栋/)
  if (northDormMatch) {
    const key = normalizeAddress(`北区学生宿舍${northDormMatch[1]}栋`)
    const exact = campusLocations.find((loc) => normalizeAddress(loc.key) === key)
    return exact || { key: `北区学生宿舍${northDormMatch[1]}栋`, latitude: 28.7486, longitude: 115.8587 }
  }
  return undefined
}

function locationAliases(name: string) {
  const aliases: string[] = []
  if (name.includes('体育馆')) aliases.push('体育馆', '南区体育馆')
  if (name.includes('大门')) aliases.push('大门', '校门', name.replace('华东交通大学', ''))
  if (name.includes('东门')) aliases.push('东门')
  if (name.includes('行政楼')) aliases.push('行政楼', '办公楼')
  if (name.includes('大学生活动中心')) aliases.push('活动中心', '大学生活动中心')
  if (name.includes('操场')) aliases.push('操场', '南区操场')
  if (name.includes('运动场')) aliases.push('运动场', '北区运动场')
  if (name.includes('工程训练中心')) aliases.push('工程训练中心', '工训中心')
  if (name.includes('软件学院')) aliases.push('软件学院')
  if (name.includes('经济管理学院')) aliases.push('经管学院', '经济管理学院')
  if (name.includes('图书馆')) aliases.push('图书馆')
  const dormNo = name.match(/学生宿舍([0-9一二三四五六七八九十]+)栋/)
  if (dormNo) aliases.push(`${dormNo[1]}栋`, `宿舍${dormNo[1]}栋`, `学生宿舍${dormNo[1]}栋`, `南区${dormNo[1]}栋`, `北区${dormNo[1]}栋`)
  if (name.includes('第一教学楼')) aliases.push('一教', '第一教学楼')
  if (name.includes('第二教学楼')) aliases.push('二教', '第二教学楼')
  if (name.includes('第三教学楼')) aliases.push('三教', '第三教学楼')
  if (name.includes('第四教学楼')) aliases.push('四教', '第四教学楼')
  if (name.includes('食堂一楼')) aliases.push('一食堂', '食堂一楼')
  if (name.includes('食堂二楼')) aliases.push('二食堂', '食堂二楼')
  if (name.includes('北区快递驿站')) aliases.push('北区快递', '菜鸟驿站', '快递驿站')
  if (name.includes('南区快递柜')) aliases.push('南区快递', '丰巢', '快递柜')
  if (name.includes('校医院')) aliases.push('校医院')
  if (name.includes('青山湖区人民政府')) aliases.push('青山湖区人民政府', '青山湖区政府', '南京东路699号', '青山湖区南京东路699号')
  return aliases.map(normalizeAddress)
}

function distance(a: { latitude: number; longitude: number }, b: { latitude: number; longitude: number }) {
  const dx = (a.latitude - b.latitude) * 111000
  const dy = (a.longitude - b.longitude) * 111000 * Math.cos((a.latitude + b.latitude) * Math.PI / 360)
  return Math.sqrt(dx * dx + dy * dy)
}

function nearestRoadNode(point: { latitude: number; longitude: number }) {
  return roadNodes.reduce((best, node) => distance(point, node) < distance(point, best) ? node : best, roadNodes[0])
}

function shortestRoadPath(startId: string, endId: string) {
  const dist: Record<string, number> = {}
  const prev: Record<string, string> = {}
  const unvisited = new Set(roadNodes.map((node) => node.id))
  roadNodes.forEach((node) => { dist[node.id] = node.id === startId ? 0 : Infinity })
  const neighbors = (id: string) => roadEdges
    .filter((edge) => edge[0] === id || edge[1] === id)
    .map((edge) => edge[0] === id ? edge[1] : edge[0])
  while (unvisited.size) {
    const current = Array.from(unvisited).sort((a, b) => dist[a] - dist[b])[0]
    if (!current || current === endId || !Number.isFinite(dist[current])) break
    unvisited.delete(current)
    neighbors(current).forEach((next) => {
      const currentNode = roadNodes.find((node) => node.id === current)!
      const nextNode = roadNodes.find((node) => node.id === next)!
      const alt = dist[current] + distance(currentNode, nextNode)
      if (alt < dist[next]) { dist[next] = alt; prev[next] = current }
    })
  }
  const path = [endId]
  while (path[0] !== startId && prev[path[0]]) path.unshift(prev[path[0]])
  return path.map((id) => roadNodes.find((node) => node.id === id)!).filter(Boolean)
}

function buildCampusRoute(start: { latitude: number; longitude: number }, target: { latitude: number; longitude: number }) {
  const startNode = nearestRoadNode(start)
  const endNode = nearestRoadNode(target)
  const roadPath = shortestRoadPath(startNode.id, endNode.id)
  return [start, ...roadPath.map((node) => ({ latitude: node.latitude, longitude: node.longitude })), target]
}

function validRoutePoint(point: { latitude: number; longitude: number }) {
  return Number.isFinite(point.latitude) && Number.isFinite(point.longitude)
    && Math.abs(point.latitude) <= 90 && Math.abs(point.longitude) <= 180
}

async function resolveNavigationRoute(start: { latitude: number; longitude: number }, target: { latitude: number; longitude: number }) {
  try {
    const route = await fetchBicyclingRoute({
      originLat: start.latitude,
      originLng: start.longitude,
      destinationLat: target.latitude,
      destinationLng: target.longitude,
    })
    const points = (route?.points || [])
      .map((point) => ({ latitude: Number(point.latitude), longitude: Number(point.longitude) }))
      .filter(validRoutePoint)
    if (points.length >= 2) {
      routeTip.value = `已通过高德导航生成当前位置到${navigationTarget.value.title}的骑行路线`
      return points
    }
  } catch (e) {}
  routeTip.value = `高德导航暂不可用，已使用校园道路生成当前位置到${navigationTarget.value.title}的参考路线`
  return buildCampusRoute(start, target)
}

function getCurrentLocation(): Promise<{ latitude: number; longitude: number }> {
  return new Promise((resolve, reject) => {
    uni.getLocation({
      type: 'gcj02',
      success: (res) => resolve({ latitude: Number(res.latitude), longitude: Number(res.longitude) }),
      fail: reject,
    })
  })
}

function getCurrentPosition(): Promise<{ latitude: number; longitude: number }> {
  return new Promise((resolve) => {
    uni.getLocation({
      type: 'gcj02',
      success: (res) => {
        const lat = Number(res.latitude || 0); const lng = Number(res.longitude || 0)
        resolve(lat && lng ? { latitude: lat, longitude: lng } : { latitude: 28.7465, longitude: 115.8602 })
      },
      fail: () => resolve({ latitude: 28.7465, longitude: 115.8602 }),
    })
  })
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

async function navigateToAddress(address: string, title: string, latitude?: number, longitude?: number) {
  const matched = findCampusLocation(address)
  const loc = latitude && longitude ? { latitude: Number(latitude), longitude: Number(longitude) } : matched
  navigationTarget.value = {
    title,
    address,
    latitude: loc?.latitude || 0,
    longitude: loc?.longitude || 0,
  }
  navigationVisible.value = true
  currentLocation.value = { latitude: 0, longitude: 0 }
  plannedRoute.value = []
  if (!loc) {
    routeTip.value = '该地址暂未匹配校园坐标'
    uni.showToast({ title: '未匹配到目标坐标', icon: 'none' })
    return
  }
  routeTip.value = '正在获取当前位置...'
  try {
    currentLocation.value = await getCurrentLocation()
    plannedRoute.value = await resolveNavigationRoute(currentLocation.value, { latitude: loc.latitude, longitude: loc.longitude })
  } catch (e) {
    plannedRoute.value = []
    routeTip.value = '已显示目标位置；授权定位后可生成从当前位置出发的路线'
    uni.showToast({ title: '已显示目标位置', icon: 'none' })
  }
}

function proofLabel(type: string) {
  const map: Record<string,string> = { PUBLISH_PROOF: '发布凭证', PICKUP_PROOF: '取件凭证', DELIVERY_PROOF: '送达凭证', DISPUTE_PROOF: '投诉凭证' }
  return map[type] || '凭证'
}

async function loadAttachmentImages() {
  await Promise.all(attachments.value.map((item) => loadAttachmentImage(item, false)))
}

async function loadAttachmentImage(item: OrderAttachment, showToast = true) {
  if (attachmentImages.value[item.id]) return
  try {
    const path = await downloadOrderAttachment(item.orderId, item.id)
    attachmentImages.value = { ...attachmentImages.value, [item.id]: path }
  } catch (e: any) {
    if (showToast) uni.showToast({ title: e.message || '图片加载失败', icon: 'none' })
  }
}

function previewAttachment(id: number) {
  const urls = Object.values(attachmentImages.value)
  const current = attachmentImages.value[id]
  if (!current) return
  uni.previewImage({ urls, current })
}

function uploadProof(type: OrderAttachment['type']): Promise<boolean> {
  if (!order.value) return Promise.resolve(false)
  return new Promise((resolve) => {
    uni.chooseImage({
      count: 1,
      sizeType: ['compressed'],
      success: async (res) => {
        try {
          await uploadOrderAttachment(order.value!.id, type, res.tempFilePaths[0])
          attachments.value = await fetchOrderAttachments(order.value!.id)
          await loadAttachmentImages()
          await loadAttachmentImages()
          uni.showToast({ title: '上传成功', icon: 'success' })
          resolve(true)
        } catch (e: any) {
          uni.showToast({ title: e.message || '上传失败', icon: 'error' })
          resolve(false)
        }
      },
      fail: () => resolve(false),
    })
  })
}

function cacheOrderUpdate(nextStatus: string, updated?: any) {
  if (!order.value) return
  const nextOrder = { ...order.value, ...(updated || {}), status: (updated && updated.status) || nextStatus }
  order.value = nextOrder
  uni.setStorageSync('lastOrderUpdate', JSON.stringify({ order: nextOrder, expiresAt: Date.now() + 30000 }))
  if (role.value === 'RUNNER') uni.setStorageSync('myOrdersMode', nextOrder.status === 'PENDING' ? 'pool' : ['COMPLETED', 'CANCELED', 'DISPUTE_RESOLVED'].includes(nextOrder.status) ? 'done' : 'running')
  if (role.value === 'STUDENT') uni.setStorageSync('myOrdersMode', 'active')
  if (role.value === 'ADMIN') uni.setStorageSync('myOrdersMode', nextOrder.status === 'PENDING' ? 'pending' : 'all')
}

async function doAccept() {
  if (!order.value) return
  const location = await getRunnerLocation()
  if (!location) { uni.showToast({ title: '请开启定位后再接单', icon: 'none' }); return }
  try { const updated = await acceptOrder(order.value.id, userId.value, location); cacheOrderUpdate('ACCEPTED', updated); uni.showToast({ title: '接单成功', icon: 'success' }); load() }
  catch (e: any) { uni.showToast({ title: e.message || '接单失败', icon: 'error' }) }
}

function uploadOptionalProof(type: OrderAttachment['type'], title: string): Promise<boolean> {
  if (!order.value) return Promise.resolve(false)
  return uploadProof(type)
}

function doCancel() {
  if (!order.value) return
  showCancelModal.value = true
}
function doRunnerCancel() {
  if (!order.value) return
  cancelRemark.value = ''
  showCancelModal.value = true
}
async function confirmCancel() {
  if (!order.value) return
  const remark = cancelRemark.value.trim()
  if (!remark) {
    uni.showToast({ title: '请输入取消原因', icon: 'none' })
    return
  }
  try {
    const updated = await cancelOrder(order.value.id, userId.value, remark)
    cacheOrderUpdate('CANCELED', updated)
    uni.showToast({ title: role.value === 'RUNNER' ? '已取消接单' : '已取消', icon: 'success' })
    showCancelModal.value = false
    cancelRemark.value = ''
    await load()
  } catch (e: any) { uni.showToast({ title: e.message, icon: 'error' }) }
}

async function doPickup() {
  if (!order.value) return
  const ok = await uploadOptionalProof(pickupProofType.value, isHelpOrder.value ? '开始处理凭证' : '取件凭证')
  if (!ok) return
  try { const updated = await pickupOrder(order.value.id, userId.value, isHelpOrder.value ? '开始处理服务' : undefined); cacheOrderUpdate('PICKED_UP', updated); uni.showToast({ title: pickupSuccessText.value, icon: 'success' }); load() }
  catch (e: any) { uni.showToast({ title: e.message, icon: 'error' }) }
}

async function doDeliver() {
  if (!order.value) return
  const ok = await uploadOptionalProof(deliverProofType.value, isHelpOrder.value ? '服务完成凭证' : '送达凭证')
  if (!ok) return
  try { const updated = await deliverOrder(order.value.id, userId.value, isHelpOrder.value ? '服务已完成' : undefined); cacheOrderUpdate('DELIVERED', updated); uni.showToast({ title: deliverSuccessText.value, icon: 'success' }); load() }
  catch (e: any) { uni.showToast({ title: e.message, icon: 'error' }) }
}

async function doComplete() {
  if (!order.value) return
  uni.showModal({
    title: '确认完成', content: '确认订单已完成？',
    success: async (res) => {
      if (!res.confirm || !order.value) return
      try { const updated = await completeOrder(order.value.id, userId.value); cacheOrderUpdate('COMPLETED', updated); uni.showToast({ title: '已完成', icon: 'success' }); load() }
      catch (e: any) { uni.showToast({ title: e.message, icon: 'error' }) }
    },
  })
}

function chooseDisputeImage(){ uni.chooseImage({count:1,sizeType:['compressed'],success:(res)=>{disputeImagePath.value=res.tempFilePaths[0]}}) }
function removeDisputeImage(){ disputeImagePath.value = '' }
function previewDisputeImage(){ if(disputeImagePath.value) uni.previewImage({ urls:[disputeImagePath.value], current:disputeImagePath.value }) }
async function doDispute() {
  if (!order.value || !disputeReason.value) { uni.showToast({ title: '请输入投诉原因', icon: 'none' }); return }
  try {
    await disputeOrder(order.value.id, { initiatorId: userId.value, reason: disputeReason.value })
    if (disputeImagePath.value) await uploadOrderAttachment(order.value.id, 'DISPUTE_PROOF', disputeImagePath.value)
    cacheOrderUpdate('DISPUTED')
    uni.showToast({ title: '投诉已提交', icon: 'success' }); showDispute.value = false; disputeReason.value = ''; disputeImagePath.value = ''; load()
  } catch (e: any) { uni.showToast({ title: e.message, icon: 'none' }) }
}

async function doAppeal() {
  if (!order.value || !appealReason.value) { uni.showToast({ title: '请输入申诉理由', icon: 'none' }); return }
  try {
    await sendOrderMessage(order.value.id, { content: `【跑腿员申诉】${appealReason.value}`, messageType: 'TEXT', receiverId: 0 })
    uni.showToast({ title: '申诉已提交，等待管理员处理', icon: 'success' }); showAppeal.value = false; appealReason.value = ''; load()
  } catch (e: any) { uni.showToast({ title: e.message, icon: 'error' }) }
}

async function doResolveDispute() {
  if (!order.value) return
  if (!orderDispute.value) { uni.showToast({ title: '未找到待处理投诉', icon: 'none' }); return }
  if (!disputeResult.value.trim()) { uni.showToast({ title: '请输入处理结果', icon: 'none' }); return }
  try {
    await resolveDispute(orderDispute.value.id, disputeResult.value.trim())
    const updated = await fetchOrderDetail(order.value.id)
    cacheOrderUpdate('DISPUTE_RESOLVED', updated)
    uni.showToast({ title: '投诉已处理', icon: 'success' })
    disputeResult.value = ''
    orderDispute.value = null
    await load()
  } catch (e: any) {
    uni.showToast({ title: e.message || '处理失败', icon: 'error' })
  }
}

async function submitRating() {
  if (!order.value || !order.value.runnerId) return
  try {
    await rateOrder(order.value.id, { fromUserId: userId.value, toUserId: order.value.runnerId, score: ratingScore.value, content: ratingContent.value.trim() })
    ratings.value = await fetchOrderRatings(order.value.id)
    showRating.value = false
    ratingContent.value = ''
    uni.showToast({ title: '评价成功', icon: 'success' })
  } catch (e: any) {
    uni.showToast({ title: e.message || '评价失败', icon: 'error' })
  }
}

onMounted(() => load())
</script>

<style scoped>
.detail-page { background: #F5F5F5; min-height: 100vh; padding: 20rpx 24rpx; }
.order-header { background: #fff; border-radius: 20rpx; padding: 28rpx; margin-bottom: 20rpx; }
.header-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12rpx; }
.order-no { font-size: 24rpx; color: #999; }
.order-title { font-size: 32rpx; font-weight: 600; color: #333; }
.express-notice { margin-top: 18rpx; padding: 18rpx 20rpx; border-radius: 16rpx; background: linear-gradient(135deg,#FF2D55,#FF7A00); }
.express-notice-title { display: block; font-size: 28rpx; color: #FFF; font-weight: 900; margin-bottom: 6rpx; }
.express-notice-text { display: block; font-size: 23rpx; color: rgba(255,255,255,.92); line-height: 34rpx; }
.status-tag { padding: 6rpx 16rpx; border-radius: 12rpx; font-size: 22rpx; color: #fff; }
.status-warning { background: #FF9500; }
.status-primary { background: #FFC300; color: #333; }
.status-success { background: #34C759; }
.status-info { background: #999; }
.status-danger { background: #FF6B6B; }
.info-card { background: #fff; border-radius: 20rpx; padding: 28rpx; margin-bottom: 20rpx; }
.quick-actions { display: flex; gap: 14rpx; margin-bottom: 20rpx; }
.mini-btn { flex: 1; height: 64rpx; line-height: 64rpx; border: none; border-radius: 32rpx; background: #fff; color: #666; font-size: 24rpx; }
.mini-btn.primary { background: #FFC300; color: #333; font-weight: 600; }
.nav-card { background: #fff; border-radius: 20rpx; padding: 24rpx; margin-bottom: 20rpx; }
.nav-card.fullscreen { position: fixed; top: 0; left: 0; right: 0; bottom: 0; z-index: 999; border-radius: 0; padding: 20rpx 24rpx; margin: 0; display: flex; flex-direction: column; }
.nav-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 20rpx; margin-bottom: 18rpx; }
.nav-head-btns { display: flex; gap: 12rpx; flex-shrink: 0; }
.nav-fs-btn { width: 100rpx; height: 54rpx; line-height: 54rpx; border: none; border-radius: 28rpx; background: #FFC300; color: #333; font-size: 24rpx; font-weight: 600; }
.nav-address { display: block; font-size: 24rpx; color: #666; line-height: 36rpx; }
.nav-close { width: 110rpx; height: 54rpx; line-height: 54rpx; border: none; border-radius: 28rpx; background: #F0F0F0; color: #666; font-size: 24rpx; flex-shrink: 0; }
.nav-map { width: 100%; height: 360rpx; border-radius: 16rpx; overflow: hidden; }
.nav-map.full { flex: 1; height: 0; border-radius: 16rpx; }
.nav-fallback { min-height: 180rpx; background: #F8F8F8; border-radius: 16rpx; padding: 28rpx; color: #666; font-size: 26rpx; line-height: 40rpx; display: flex; align-items: center; }
.nav-actions { display: flex; gap: 14rpx; margin-top: 18rpx; }
.route-tip { flex: 1; min-height: 64rpx; display: flex; align-items: center; color: #666; font-size: 24rpx; line-height: 34rpx; }
.info-row { display: flex; justify-content: space-between; padding: 14rpx 0; border-bottom: 1rpx solid #F5F5F5; }
.info-row.address-row { align-items: flex-start; gap: 24rpx; }
.info-label { font-size: 26rpx; color: #666; }
.info-value { font-size: 26rpx; color: #333; max-width: 400rpx; text-align: right; }
.info-value.address-value { flex: 1; max-width: none; line-height: 38rpx; word-break: break-all; }
.timeout-card { background: #FFF1F0; border-radius: 20rpx; padding: 22rpx 26rpx; margin-bottom: 20rpx; }
.timeout-title { display: block; font-size: 28rpx; color: #FF3B30; font-weight: 800; margin-bottom: 8rpx; }
.timeout-text { display: block; font-size: 24rpx; color: #A94442; line-height: 36rpx; }
.info-value.fee { color: #FF9500; font-weight: bold; font-size: 30rpx; }
.addon-total { background: #FFF8E1; margin: 0 -28rpx; padding: 14rpx 28rpx; border-bottom:none }
.timeline-card { background: #fff; border-radius: 20rpx; padding: 28rpx; margin-bottom: 20rpx; }
.chat-card,.proof-card,.rating-card { background: #fff; border-radius: 20rpx; padding: 28rpx; margin-bottom: 20rpx; }
.admin-dispute-card { background: #fff; border-radius: 20rpx; padding: 28rpx; margin-bottom: 20rpx; }
.dispute-info { display: flex; flex-direction: column; gap: 10rpx; padding: 18rpx 0; }
.dispute-line { font-size: 26rpx; color: #555; line-height: 38rpx; word-break: break-all; }
.preset-row { display: flex; gap: 12rpx; flex-wrap: wrap; margin: 12rpx 0 18rpx; }
.preset { padding: 10rpx 16rpx; background: #F5F5F5; color: #333; border-radius: 12rpx; font-size: 22rpx; }
.preset.danger { background: #FFF1F0; color: #FF6B6B; }
.preset.warn { background: #FFF8E1; color: #FF9500; }
.admin-dispute-input { width: 100%; min-height: 140rpx; background: #F8F8F8; border-radius: 14rpx; padding: 18rpx; font-size: 26rpx; box-sizing: border-box; margin-bottom: 18rpx; }
.card-title { font-size: 28rpx; font-weight: 600; color: #333; margin-bottom: 20rpx; display: block; }
.chat-empty { color: #999; font-size: 24rpx; padding: 20rpx 0; }
.msg { max-width: 86%; margin-bottom: 16rpx; display: flex; flex-direction: column; gap: 4rpx; }
.msg.mine { margin-left: auto; align-items: flex-end; }
.msg-text { background: #F5F5F5; color: #333; font-size: 26rpx; line-height: 38rpx; padding: 14rpx 18rpx; border-radius: 14rpx; }
.msg.mine .msg-text { background: #FFF3BF; }
.msg-time,.proof-time { font-size: 20rpx; color: #999; }
.chat-input-row { display: flex; gap: 12rpx; align-items: center; margin-top: 16rpx; }
.chat-input { flex: 1; height: 64rpx; background: #F8F8F8; border-radius: 32rpx; padding: 0 22rpx; font-size: 24rpx; }
.send-btn,.upload-btn { height: 64rpx; line-height: 64rpx; border: none; border-radius: 32rpx; background: #FFC300; color: #333; font-size: 24rpx; font-weight: 600; padding: 0 24rpx; }
.proof-head { display: flex; justify-content: space-between; align-items: center; }
.proof-item { display: flex; flex-direction: column; gap: 12rpx; padding: 16rpx 0; border-top: 1rpx solid #F5F5F5; font-size: 24rpx; color: #333; }
.proof-meta { display: flex; flex-direction: column; gap: 6rpx; }
.proof-image { width: 220rpx; height: 220rpx; border-radius: 14rpx; background: #F5F5F5; }
.proof-load-btn { width: 220rpx; height: 58rpx; line-height: 58rpx; margin: 0; border: none; border-radius: 29rpx; background: #FFC300; color: #333; font-size: 24rpx; }
/* 顺路加带 */
.addon-card{background:#fff;border-radius:20rpx;padding:28rpx;margin-bottom:20rpx}
.addon-item{padding:16rpx 0;border-bottom:1rpx solid #F5F5F5}
.addon-item:last-child{border-bottom:none}
.addon-pending{border-left:6rpx solid #FF9500;padding-left:16rpx}
.addon-accepted{border-left:6rpx solid #34C759;padding-left:16rpx;background:#F6FFF6}
.addon-rejected{border-left:6rpx solid #CCC;padding-left:16rpx;opacity:.6}
.addon-canceled{border-left:6rpx solid #CCC;padding-left:16rpx;opacity:.6;text-decoration:line-through}
.addon-head{display:flex;justify-content:space-between;align-items:center;margin-bottom:8rpx}
.addon-title{font-size:26rpx;font-weight:600;color:#333}
.addon-status{font-size:20rpx;padding:4rpx 12rpx;border-radius:8rpx;color:#FFF}
.addon-content{display:block;font-size:24rpx;color:#666;margin-bottom:6rpx;line-height:36rpx}
.addon-route{display:flex;flex-direction:column;gap:4rpx;margin-bottom:6rpx;font-size:22rpx;color:#888}
.addon-route-item{line-height:36rpx;color:#888}
.addon-route-item.clickable{color:#1976D2}
.addon-meta{display:flex;justify-content:space-between;font-size:22rpx;color:#999}
.addon-actions{margin-top:14rpx}
.addon-action-btns{display:flex;gap:14rpx;align-items:stretch}
.addon-accept-btn{flex:1;display:flex;align-items:center;gap:14rpx;padding:18rpx 20rpx;background:linear-gradient(135deg,#34C759,#30B350);border-radius:16rpx;color:#FFF}
.addon-action-icon{width:40rpx;height:40rpx;border-radius:20rpx;background:rgba(255,255,255,.25);display:flex;align-items:center;justify-content:center;font-size:22rpx;font-weight:900;flex-shrink:0}
.addon-action-info{display:flex;flex-direction:column;gap:2rpx}
.addon-action-title{font-size:26rpx;font-weight:700}
.addon-action-sub{font-size:20rpx;opacity:.85}
.addon-reject-btn{flex-shrink:0;display:flex;align-items:center;gap:8rpx;padding:18rpx 24rpx;background:#F5F5F5;border-radius:16rpx;color:#999;font-size:24rpx}
.addon-cancel-btn{text-align:center;margin-top:10rpx;padding:10rpx;font-size:22rpx;color:#BBB}
.addon-actions .mini-btn{flex:0;padding:8rpx 20rpx;font-size:22rpx;height:48rpx;line-height:48rpx}
.mini-btn.success{background:#34C759;color:#FFF}
.mini-btn.danger{background:#FF6B6B;color:#FFF}
.addon-form{margin-top:20rpx;padding-top:20rpx;border-top:1rpx solid #F0F0F0}
.addon-form-title{font-size:26rpx;font-weight:600;color:#333;display:block;margin-bottom:14rpx}
.addon-switch-row{display:flex;align-items:flex-start;gap:16rpx;margin-bottom:18rpx}
.addon-switch-label{font-size:24rpx;color:#666;font-weight:600;padding-top:6rpx;flex-shrink:0}
.addon-switch{flex:1;display:flex;border-radius:14rpx;overflow:hidden;border:2rpx solid #E0E0E0}
.addon-switch-opt{flex:1;text-align:center;padding:16rpx 10rpx;background:#F8F8F8;font-size:24rpx;color:#999;display:flex;flex-direction:column;gap:4rpx;min-width:0}
.addon-switch-opt.active{background:#FFF8E1;color:#FF9500;font-weight:600;border:2rpx solid #FFC300;margin:-2rpx}
.addon-switch-hint{font-size:20rpx;color:#BBB;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.addon-switch-opt.active .addon-switch-hint{color:#CC8800}
.addon-addr-notice{font-size:22rpx;color:#FF9500;background:#FFF8E1;padding:12rpx 16rpx;border-radius:10rpx;margin-bottom:14rpx}
.addon-addr-section{margin-bottom:12rpx}
.addon-addr-label-row{display:flex;align-items:center;justify-content:space-between;margin-bottom:8rpx}
.addon-addr-label{font-size:24rpx;color:#666;font-weight:600}
.addon-lock-tag{font-size:20rpx;padding:6rpx 14rpx;border-radius:14rpx;background:#F0F0F0;color:#999}
.addon-lock-tag.active{background:#FFF8E1;color:#FF9500;font-weight:600}
.addon-addr-row{display:flex;align-items:center;gap:12rpx;padding:14rpx 0;border-bottom:1rpx solid #F5F5F5;margin-bottom:12rpx}
.addon-addr-row.locked{background:#FAFAFA;border-radius:10rpx;padding:14rpx 12rpx}
.addon-addr-row.free{flex-direction:column;align-items:stretch;gap:10rpx}
.addon-free-input-row{width:100%}
.addon-free-picked{padding:10rpx 0}
.addon-free-picked .addon-addr-text{font-size:24rpx;color:#333}
.addon-free-picked .addon-addr-text.any{color:#FF9500;font-size:26rpx;font-weight:600}
.addon-free-btns{display:flex;gap:12rpx}
.addon-free-btn{flex:1;text-align:center;padding:12rpx 0;border-radius:10rpx;background:#F0F0F0;color:#666;font-size:24rpx}
.addon-free-btn.active{background:#E3F2FD;color:#1976D2;font-weight:600}
.addon-free-btn.map{background:#FFC300;color:#333;font-weight:600}
.addon-addr-input{flex:1;font-size:24rpx;color:#333;height:56rpx;width:100%}
.addon-map-btn{font-size:36rpx;padding:4rpx 8rpx;flex-shrink:0}
.addon-estimate{font-size:24rpx;color:#FF9500;font-weight:600}
.addon-estimate-hint{font-size:24rpx;color:#CCC}
.addon-addr-dot{width:40rpx;height:40rpx;border-radius:20rpx;display:flex;align-items:center;justify-content:center;font-size:20rpx;font-weight:700;color:#FFF;flex-shrink:0}
.addon-addr-dot.pickup{background:#333}.addon-addr-dot.delivery{background:#FFC300;color:#333}
.addon-addr-text{flex:1;font-size:24rpx;color:#666;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.addon-addr-nav{font-size:22rpx;color:#FF9500;flex-shrink:0}
.addon-input{width:100%;height:64rpx;background:#F8F8F8;border-radius:10rpx;padding:0 16rpx;font-size:24rpx;box-sizing:border-box;margin-bottom:12rpx}
.addon-textarea{width:100%;height:120rpx;background:#F8F8F8;border-radius:10rpx;padding:14rpx 16rpx;font-size:24rpx;box-sizing:border-box;margin-bottom:12rpx}
.addon-fee-row{display:flex;align-items:center;gap:12rpx;margin-bottom:16rpx;font-size:26rpx;color:#333}
.addon-fee-input{width:120rpx;height:56rpx;background:#F8F8F8;border-radius:10rpx;padding:0 12rpx;font-size:26rpx;text-align:center}

.rating-item { display: flex; flex-direction: column; gap: 8rpx; padding: 16rpx 0; border-top: 1rpx solid #F5F5F5; }
.rating-stars { color: #FFC300; font-size: 30rpx; letter-spacing: 0; }
.rating-content { font-size: 24rpx; color: #666; line-height: 36rpx; }
.star-row { display: flex; justify-content: center; gap: 16rpx; margin-bottom: 24rpx; }
.star { font-size: 52rpx; color: #DDD; }
.star.active { color: #FFC300; }
.timeline-item { display: flex; padding-left: 20rpx; }
.timeline-dot { width: 14rpx; height: 14rpx; border-radius: 50%; background: #FFC300; margin-top: 8rpx; margin-right: 16rpx; flex-shrink: 0; }
.timeline-content { padding-bottom: 24rpx; border-left: 2rpx solid #E0E0E0; padding-left: 16rpx; }
.timeline-item:last-child .timeline-content { border-left-color: transparent; }
.timeline-status { font-size: 26rpx; color: #333; display: block; }
.timeline-time { font-size: 22rpx; color: #999; }
.actions { display: flex; flex-wrap: wrap; gap: 20rpx; padding: 10rpx 0 80rpx; }
.action-btn { flex: 1; min-width: 180rpx; height: 80rpx; line-height: 80rpx; font-size: 28rpx; border-radius: 40rpx; border: none; color: #fff; }
.action-btn.full { width: 100%; flex-basis: 100%; }
.action-btn.primary { background: linear-gradient(135deg, #FFC300, #FFB000); color: #333; font-weight: 600; }
.action-btn.success { background: #34C759; }
.action-btn.danger { background: #FF6B6B; }
.action-btn.warn { background: #FF9500; }
.modal-mask { position: fixed; top: 0; left: 0; right: 0; bottom: 0; background: rgba(0,0,0,0.5); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal-box { width: 600rpx; background: #fff; border-radius: 20rpx; padding: 40rpx; }
.modal-title { font-size: 32rpx; font-weight: 600; text-align: center; display: block; margin-bottom: 30rpx; color: #333; }
.modal-textarea { width: 100%; height: 200rpx; background: #F8F8F8; border-radius: 12rpx; padding: 20rpx; font-size: 28rpx; box-sizing: border-box; }
.dispute-proof-row { display: flex; align-items: center; gap: 16rpx; margin-top: 16rpx; }
.dispute-proof-upload { flex: 1; height: 100rpx; border: 2rpx dashed #DDD; border-radius: 12rpx; display: flex; align-items: center; justify-content: center; color: #999; font-size: 24rpx; background: #FAFAFA; }
.dispute-proof-preview { width: 120rpx; height: 120rpx; border-radius: 12rpx; overflow: hidden; background: #F5F5F5; }
.dispute-proof-preview image { width: 100%; height: 100%; }
.dispute-proof-del { font-size: 24rpx; color: #FF6B6B; flex-shrink: 0; }
.modal-btns { display: flex; gap: 20rpx; margin-top: 30rpx; }
.btn-cancel { flex: 1; height: 72rpx; line-height: 72rpx; background: #F0F0F0; color: #666; border-radius: 36rpx; font-size: 28rpx; border: none; }
.btn-confirm { flex: 1; height: 72rpx; line-height: 72rpx; background: #FFC300; color: #333; border-radius: 36rpx; font-size: 28rpx; font-weight: 600; border: none; }
.loading { text-align: center; padding-top: 200rpx; color: #999; }
.admin-notes { width: 100%; background: #FFF8E1; border-radius: 12rpx; padding: 16rpx 20rpx; margin-top: 10rpx; }
.admin-note-title { display: block; font-size: 22rpx; color: #FF9500; font-weight: 600; margin-bottom: 8rpx; }
.admin-note-text { display: block; font-size: 20rpx; color: #666; line-height: 30rpx; }
</style>
