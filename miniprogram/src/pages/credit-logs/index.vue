<template>
  <view class="page">
    <view class="summary-card">
      <text class="sum-label">当前信用分</text>
      <text class="sum-value" :class="scoreClass">{{score}}</text>
    </view>
    <view class="list-title">变动记录</view>
    <view v-if="logs.length===0" class="empty"><text>暂无记录</text></view>
    <view v-for="l in logs" :key="l.id" class="log-item" @tap="openLog(l)">
      <view class="log-left"><text class="log-reason">{{l.reason}}</text><text class="log-meta">{{orderSummary(l.orderId)}}</text><text class="log-time">{{l.createTime}}</text></view>
      <text class="log-delta" :class="l.changeValue>=0?'up':'down'">{{l.changeValue>=0?'+':''}}{{l.changeValue}}</text>
    </view>

    <view class="modal-mask" v-if="selectedLog" @tap="selectedLog=null">
      <view class="detail-card" @tap.stop>
        <text class="modal-title">信用分详情</text>
        <view class="detail-row"><text class="detail-label">分值变动</text><text class="detail-value" :class="selectedLog.changeValue>=0?'up':'down'">{{selectedLog.changeValue>=0?'+':''}}{{selectedLog.changeValue}}</text></view>
        <view class="detail-row"><text class="detail-label">变动后分数</text><text class="detail-value">{{selectedLog.scoreAfter}}</text></view>
        <view class="detail-row"><text class="detail-label">关联订单</text><text class="detail-value">{{orderSummary(selectedLog.orderId, true)}}</text></view>
        <view class="detail-row vertical"><text class="detail-label">原因说明</text><text class="detail-value text">{{selectedLog.reason || '暂无说明'}}</text></view>
        <view class="detail-row"><text class="detail-label">发生时间</text><text class="detail-value">{{selectedLog.createTime}}</text></view>
        <view class="modal-actions">
          <text class="modal-cancel" @tap="selectedLog=null">关闭</text>
          <text v-if="selectedLog.orderId" class="modal-confirm" @tap="goOrder(selectedLog.orderId)">查看订单</text>
        </view>
      </view>
    </view>
  </view>
</template>
<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { fetchCreditScoreLogs, fetchOrderDetail, fetchUser } from '../../api/index'
import type { CreditScoreLog, ErrandOrder } from '../../api/types'
const logs=ref<CreditScoreLog[]>([]); const score=ref(0); const userId=ref(0)
const selectedLog=ref<CreditScoreLog|null>(null)
const orderMap=ref<Record<number, ErrandOrder>>({})
const scoreClass=computed(()=>score.value>=80?'good':score.value>=60?'warn':'bad')
async function load(){
  try{
    const u=await fetchUser(userId.value);score.value=u.creditScore||100
    logs.value=await fetchCreditScoreLogs(userId.value)
    await loadRelatedOrders()
  }catch(e:any){}
}
onMounted(()=>{
  const c=uni.getStorageSync('currentUser')
  if(c){try{const u=JSON.parse(c);userId.value=u.id||0}catch(e){}}
  if(userId.value)load()
})
function openLog(log: CreditScoreLog){selectedLog.value=log}
async function loadRelatedOrders(){
  const ids=Array.from(new Set(logs.value.map(l=>l.orderId).filter(Boolean))) as number[]
  if(ids.length===0){orderMap.value={};return}
  const details=await Promise.all(ids.map(async id=>{try{return await fetchOrderDetail(id)}catch{return null}}))
  const next:Record<number,ErrandOrder>={}
  details.forEach(o=>{if(o)next[o.id]=o})
  orderMap.value=next
}
function orderSummary(orderId?: number, detail=false){
  if(!orderId)return '无关联订单'
  const order=orderMap.value[orderId]
  if(!order)return detail ? `订单 ${orderId}（加载中）` : '关联订单加载中'
  const orderNo=order.orderNo || `订单 ${orderId}`
  return `${orderNo} · ${order.title || '未命名订单'}`
}
function goOrder(orderId?: number){
  if(!orderId)return
  selectedLog.value=null
  uni.navigateTo({url:`/pages/order-detail/index?id=${orderId}`})
}
</script>
<style scoped>
.page{background:#F5F5F5;min-height:100vh}
.summary-card{background:linear-gradient(135deg,#FFC300,#FFB000);margin:20rpx 24rpx;border-radius:24rpx;padding:40rpx;text-align:center}
.sum-label{font-size:28rpx;color:rgba(0,0,0,.5);display:block}
.sum-value{font-size:72rpx;font-weight:800;color:#333;display:block;margin-top:10rpx}
.sum-value.good{color:#34C759}.sum-value.warn{color:#FF9500}.sum-value.bad{color:#FF6B6B}
.list-title{font-size:28rpx;font-weight:700;padding:20rpx 30rpx}
.empty{text-align:center;padding:100rpx 0;color:#999}
.log-item{display:flex;justify-content:space-between;align-items:center;margin:0 24rpx 2rpx;background:#FFF;padding:24rpx;border-radius:0}
.log-left{display:flex;flex-direction:column;gap:6rpx;flex:1;min-width:0;padding-right:20rpx}
.log-reason{font-size:28rpx;color:#333;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.log-meta{font-size:23rpx;color:#666}
.log-time{font-size:22rpx;color:#999}
.log-delta{font-size:36rpx;font-weight:700}
.log-delta.up{color:#34C759}.log-delta.down{color:#FF6B6B}
.modal-mask{position:fixed;top:0;left:0;right:0;bottom:0;background:rgba(0,0,0,.45);display:flex;align-items:center;justify-content:center;z-index:100}
.detail-card{width:620rpx;background:#FFF;border-radius:24rpx;padding:36rpx}
.modal-title{font-size:32rpx;font-weight:700;color:#333;display:block;margin-bottom:18rpx;text-align:center}
.detail-row{display:flex;justify-content:space-between;gap:24rpx;padding:18rpx 0;border-bottom:1rpx solid #F5F5F5}
.detail-row.vertical{flex-direction:column;gap:10rpx}
.detail-label{font-size:24rpx;color:#999;flex-shrink:0}
.detail-value{font-size:26rpx;color:#333;text-align:right;word-break:break-all}
.detail-value.text{text-align:left;line-height:38rpx}
.detail-value.up{color:#34C759;font-weight:700}.detail-value.down{color:#FF6B6B;font-weight:700}
.modal-actions{display:flex;justify-content:flex-end;gap:30rpx;margin-top:30rpx}
.modal-cancel{font-size:28rpx;color:#999;padding:10rpx 20rpx}
.modal-confirm{font-size:28rpx;color:#FFC300;font-weight:700;padding:10rpx 20rpx}
</style>
