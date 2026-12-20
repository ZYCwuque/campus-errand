<template>
  <view class="wallet-page">
    <view class="wallet-card">
      <text class="wallet-label">钱包余额</text>
      <text class="wallet-balance">¥{{ balance.toFixed(2) }}</text>
      <view class="wallet-actions">
        <view v-if="userRole === 'STUDENT'" class="action-btn recharge" @tap="showRecharge = true">充值</view>
        <view v-if="userRole !== 'ADMIN'" class="action-btn withdraw" :class="{ full: userRole !== 'STUDENT' }" @tap="showWithdraw = true">提现</view>
      </view>
    </view>

    <!-- 充值弹窗 -->
    <view class="modal-mask" v-if="showRecharge" @tap="showRecharge = false">
      <view class="modal-card" @tap.stop>
        <text class="modal-title">充值金额</text>
        <input v-model.number="rechargeAmount" class="modal-input" type="digit" placeholder="请输入金额" />
        <view class="modal-actions">
          <text class="modal-cancel" @tap="showRecharge = false">取消</text>
          <text class="modal-confirm" @tap="doRecharge">确认</text>
        </view>
      </view>
    </view>

    <!-- 提现弹窗 -->
    <view class="modal-mask" v-if="showWithdraw" @tap="showWithdraw = false">
      <view class="modal-card" @tap.stop>
        <text class="modal-title">提现金额</text>
        <input v-model.number="withdrawAmount" class="modal-input" type="digit" placeholder="请输入金额" />
        <view class="modal-actions">
          <text class="modal-cancel" @tap="showWithdraw = false">取消</text>
          <text class="modal-confirm" @tap="doWithdraw">确认</text>
        </view>
      </view>
    </view>

    <view class="section">
      <text class="section-title">交易记录</text>
      <view v-if="transactions.length === 0" class="empty"><text class="empty-text">暂无交易记录</text></view>
      <view v-for="tx in transactions" :key="tx.id" class="tx-item" @tap="openTx(tx)">
        <view class="tx-left">
          <text class="tx-type">{{ transactionTypeText(tx) }}</text>
          <text v-if="tx.orderId" class="tx-order">{{ orderSummary(tx.orderId) }}</text>
          <text class="tx-desc">{{ tx.remark || '点击查看交易详情' }}</text>
          <text class="tx-time">{{ tx.createTime }}</text>
        </view>
        <text class="tx-amount" :class="displayAmount(tx) >= 0 ? 'positive' : 'negative'">{{ displayAmount(tx) >= 0 ? '+' : '' }}{{ displayAmount(tx).toFixed(2) }}</text>
      </view>
    </view>

    <view class="modal-mask" v-if="selectedTx" @tap="selectedTx = null">
      <view class="detail-card" @tap.stop>
        <text class="modal-title">交易详情</text>
        <view class="detail-row"><text class="detail-label">交易类型</text><text class="detail-value">{{ transactionTypeText(selectedTx) }}</text></view>
        <view class="detail-row"><text class="detail-label">变动金额</text><text class="detail-value" :class="displayAmount(selectedTx) >= 0 ? 'positive' : 'negative'">{{ displayAmount(selectedTx) >= 0 ? '+' : '' }}{{ displayAmount(selectedTx).toFixed(2) }}</text></view>
        <view class="detail-row"><text class="detail-label">交易后余额</text><text class="detail-value">¥{{ Number(selectedTx.balanceAfter || 0).toFixed(2) }}</text></view>
        <view class="detail-row"><text class="detail-label">关联订单</text><text class="detail-value">{{ orderSummary(selectedTx.orderId, true) }}</text></view>
        <view class="detail-row vertical"><text class="detail-label">说明</text><text class="detail-value text">{{ selectedTx.remark || '暂无说明' }}</text></view>
        <view class="detail-row"><text class="detail-label">发生时间</text><text class="detail-value">{{ selectedTx.createTime }}</text></view>
        <view class="modal-actions">
          <text class="modal-cancel" @tap="selectedTx = null">关闭</text>
          <text v-if="selectedTx.orderId" class="modal-confirm" @tap="goOrder(selectedTx.orderId)">查看订单</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { fetchUser, rechargeWallet, withdrawWallet, fetchWalletTransactions, fetchOrderDetail } from '../../api/index'
import type { ErrandOrder, WalletTransaction } from '../../api/types'
import { txText } from '../../utils/format'

const balance = ref(0)
const userId = ref(0)
const userRole = ref('')
const transactions = ref<WalletTransaction[]>([])
const showRecharge = ref(false)
const showWithdraw = ref(false)
const rechargeAmount = ref(10)
const withdrawAmount = ref(10)
const selectedTx = ref<WalletTransaction | null>(null)
const orderMap = ref<Record<number, ErrandOrder>>({})

function transactionTypeText(tx: WalletTransaction & { transactionType?: string; bizType?: string }) {
  return txText(tx.type || tx.transactionType || tx.bizType)
}

function displayAmount(tx: WalletTransaction & { transactionType?: string; bizType?: string }) {
  const type = String(tx.type || tx.transactionType || tx.bizType || '').toUpperCase()
  const value = Math.abs(Number(tx.amount || 0))
  if (['FREEZE', 'ADD_ON_FREEZE', 'WITHDRAW', 'WITHDRAWAL', 'PAY', 'ORDER_FREEZE'].includes(type)) return -value
  return value
}

async function load() {
  try {
    const user = await fetchUser(userId.value)
    balance.value = user.walletBalance || 0
    uni.setStorageSync('currentUser', JSON.stringify(user))
    const txs = await fetchWalletTransactions(userId.value)
    transactions.value = txs
    await loadRelatedOrders()
  } catch (e: any) { uni.showToast({ title: e.message || '加载失败', icon: 'none' }) }
}

async function doRecharge() {
  if (!rechargeAmount.value || rechargeAmount.value <= 0) { uni.showToast({ title: '请输入有效金额', icon: 'none' }); return }
  try { const user = await rechargeWallet(userId.value, rechargeAmount.value); balance.value = user.walletBalance || 0; uni.setStorageSync('currentUser', JSON.stringify(user)); uni.showToast({ title: '充值成功', icon: 'success' }); showRecharge.value = false; load() }
  catch (e: any) { uni.showToast({ title: e.message || '充值失败', icon: 'error' }) }
}

async function doWithdraw() {
  if (!withdrawAmount.value || withdrawAmount.value <= 0) { uni.showToast({ title: '请输入有效金额', icon: 'none' }); return }
  try { const user = await withdrawWallet(userId.value, withdrawAmount.value); balance.value = user.walletBalance || 0; uni.setStorageSync('currentUser', JSON.stringify(user)); uni.showToast({ title: '提现成功，余额已更新', icon: 'success' }); showWithdraw.value = false; load() }
  catch (e: any) { uni.showToast({ title: e.message || '提现失败', icon: 'error' }) }
}

function openTx(tx: WalletTransaction) {
  selectedTx.value = tx
}

async function loadRelatedOrders() {
  const ids = Array.from(new Set(transactions.value.map(tx => tx.orderId).filter(Boolean))) as number[]
  if (ids.length === 0) { orderMap.value = {}; return }
  const details = await Promise.all(ids.map(async id => { try { return await fetchOrderDetail(id) } catch { return null } }))
  const next: Record<number, ErrandOrder> = {}
  details.forEach(order => { if (order) next[order.id] = order })
  orderMap.value = next
}

function orderSummary(orderId?: number, detail = false) {
  if (!orderId) return '无关联订单'
  const order = orderMap.value[orderId]
  if (!order) return detail ? `订单 ${orderId}（加载中）` : '关联订单加载中'
  const orderNo = order.orderNo || `订单 ${orderId}`
  return `${orderNo} · ${order.title || '未命名订单'}`
}

function goOrder(orderId?: number) {
  if (!orderId) return
  selectedTx.value = null
  uni.navigateTo({ url: `/pages/order-detail/index?id=${orderId}` })
}

onMounted(() => {
  const cached = uni.getStorageSync('currentUser')
  if (cached) { try { const user = JSON.parse(cached); userId.value = user.id || 0; userRole.value = user.role || ''; balance.value = user.walletBalance || 0 } catch { } }
  if (userId.value) load()
})
</script>

<style scoped>
.wallet-page { background: #F5F5F5; min-height: 100vh; }
.wallet-card { background: linear-gradient(135deg, #FFC300, #FFB000); margin: 20rpx 24rpx; border-radius: 24rpx; padding: 40rpx 36rpx; display: flex; flex-direction: column; align-items: center; }
.wallet-label { font-size: 26rpx; color: rgba(0,0,0,0.5); }
.wallet-balance { font-size: 64rpx; font-weight: 800; color: #333; margin: 16rpx 0; }
.wallet-actions { display: flex; gap: 24rpx; margin-top: 10rpx; }
.action-btn { padding: 14rpx 40rpx; border-radius: 36rpx; font-size: 26rpx; font-weight: 600; }
.action-btn.recharge { background: #FFF; color: #333; }
.action-btn.withdraw { background: rgba(255,255,255,0.4); color: #333; }
.action-btn.withdraw.full { padding: 14rpx 80rpx; }
.modal-mask { position: fixed; top: 0; left: 0; right: 0; bottom: 0; background: rgba(0,0,0,0.4); display: flex; align-items: center; justify-content: center; z-index: 100; }
.modal-card { width: 560rpx; background: #FFF; border-radius: 24rpx; padding: 40rpx; }
.modal-title { font-size: 32rpx; font-weight: 700; color: #333; display: block; margin-bottom: 24rpx; }
.modal-input { width: 100%; height: 80rpx; background: #F8F8F8; border-radius: 12rpx; padding: 0 20rpx; font-size: 32rpx; box-sizing: border-box; }
.modal-actions { display: flex; justify-content: flex-end; gap: 30rpx; margin-top: 30rpx; }
.modal-cancel { font-size: 28rpx; color: #999; padding: 10rpx 20rpx; }
.modal-confirm { font-size: 28rpx; color: #FFC300; font-weight: 700; padding: 10rpx 20rpx; }
.section { margin: 0 24rpx; background: #FFF; border-radius: 20rpx; padding: 28rpx; }
.section-title { font-size: 30rpx; font-weight: 700; color: #333; display: block; margin-bottom: 20rpx; }
.empty { text-align: center; padding: 60rpx 0; }
.empty-text { color: #999; font-size: 26rpx; }
.tx-item { display: flex; justify-content: space-between; align-items: center; padding: 20rpx 0; border-bottom: 1rpx solid #F5F5F5; }
.tx-item:last-child { border-bottom: none; }
.tx-left { display: flex; flex-direction: column; gap: 6rpx; flex: 1; min-width: 0; padding-right: 20rpx; }
.tx-type { font-size: 28rpx; color: #333; }
.tx-order { font-size: 23rpx; color: #444; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tx-desc { font-size: 24rpx; color: #666; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tx-time { font-size: 22rpx; color: #999; }
.tx-amount { font-size: 30rpx; font-weight: 600; }
.tx-amount.positive { color: #34C759; }
.tx-amount.negative { color: #FF6B6B; }
.detail-card { width: 620rpx; background: #FFF; border-radius: 24rpx; padding: 36rpx; }
.detail-row { display: flex; justify-content: space-between; gap: 24rpx; padding: 18rpx 0; border-bottom: 1rpx solid #F5F5F5; }
.detail-row.vertical { flex-direction: column; gap: 10rpx; }
.detail-label { font-size: 24rpx; color: #999; flex-shrink: 0; }
.detail-value { font-size: 26rpx; color: #333; text-align: right; word-break: break-all; }
.detail-value.text { text-align: left; line-height: 38rpx; }
.detail-value.positive { color: #34C759; font-weight: 700; }
.detail-value.negative { color: #FF6B6B; font-weight: 700; }
</style>
