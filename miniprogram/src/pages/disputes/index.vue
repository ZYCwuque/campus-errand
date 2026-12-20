<template>
  <view class="page">
    <view class="top-bar"><text class="title">投诉处理</text></view>
    <view v-if="list.length===0" class="empty"><text>暂无投诉</text></view>
    <view v-for="item in list" :key="item.dispute.id" class="card">
      <view class="card-head">
        <text class="card-id">投诉 #{{item.dispute.id}}</text>
        <text class="card-status" :class="item.dispute.status==='RESOLVED'?'resolved':'active'">{{item.dispute.status==='RESOLVED'?'已处理':'处理中'}}</text>
      </view>
      <text class="card-reason">{{item.dispute.reason}}</text>

      <!-- 关联订单信息 -->
      <view v-if="item.order" class="order-info">
        <text class="section-label">关联订单</text>
        <view class="order-row"><text class="olabel">订单号</text><text class="ovalue">{{item.order.orderNo}}</text></view>
        <view class="order-row"><text class="olabel">标题</text><text class="ovalue">{{item.order.title}}</text></view>
        <view class="order-row"><text class="olabel">状态</text><text class="ovalue">{{statusText(item.order.status, item.order)}}</text></view>
        <view class="order-row"><text class="olabel">取件地址</text><text class="ovalue">{{item.order.pickupAddress}}</text></view>
        <view class="order-row"><text class="olabel">送达地址</text><text class="ovalue">{{item.order.deliveryAddress}}</text></view>
        <view class="order-row"><text class="olabel">报酬</text><text class="ovalue fee">¥{{Number(item.order.fee||0).toFixed(2)}}</text></view>
        <view class="order-detail-btn" @tap="goOrder(item.dispute.orderId)">查看完整订单 ›</view>
      </view>

      <!-- 双方联系方式 -->
      <view class="contact-section">
        <text class="section-label">联系方式</text>
        <view class="contact-row">
          <view class="contact-card student">
            <text class="contact-role">🎓 发布者（学生）</text>
            <text class="contact-name">{{item.requester?.nickname || '未知'}}</text>
            <text class="contact-phone" @tap="copyPhone(item.requester?.phone)">{{item.requester?.phone || '未填写手机号'}}</text>
          </view>
          <view class="contact-card runner" v-if="item.runner">
            <text class="contact-role">🏃 跑腿员</text>
            <text class="contact-name">{{item.runner.nickname || '未知'}}</text>
            <text class="contact-phone" @tap="copyPhone(item.runner.phone)">{{item.runner.phone || '未填写手机号'}}</text>
          </view>
        </view>
      </view>

      <view v-if="item.dispute.adminResult" class="card-result">处理结果：{{item.dispute.adminResult}}</view>

      <view v-if="item.dispute.status!=='RESOLVED'" class="card-actions">
        <view class="preset-row">
          <text class="preset danger" @tap="results[item.dispute.id]='投诉成功：跑腿员责任，扣信用分'">投诉成功</text>
          <text class="preset" @tap="results[item.dispute.id]='投诉不成立：双方继续沟通'">投诉不成立</text>
          <text class="preset warn" @tap="results[item.dispute.id]='恶意投诉：信息不实，扣发起人信用分'">恶意投诉</text>
        </view>
        <input v-model="results[item.dispute.id]" placeholder="输入处理结果" class="res-input"/>
        <text class="res-btn" @tap="resolve(item.dispute.id)">确认处理</text>
      </view>
    </view>
  </view>
</template>
<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { fetchDisputes, resolveDispute, fetchDisputeDetail, fetchOrderDetail } from '../../api/index'
import type { Dispute, DisputeDetail } from '../../api/types'
import { statusText } from '../../utils/orderStatus'
const list=ref<(DisputeDetail & { dispute: Dispute })[]>([]); const results=reactive<Record<number,string>>({})
async function load(){
  try{
    const disputes=await fetchDisputes()
    const details=await Promise.all(disputes.map(async (d: Dispute)=>{
      try{return await fetchDisputeDetail(d.id)}
      catch(e){return {dispute:d,order:null,requester:null,runner:null,suggestion:''}}
    }))
    list.value=details.filter(Boolean).sort((a,b)=>a.dispute.status==='PENDING'?-1:b.dispute.status==='PENDING'?1:0) as any
  }catch(e:any){uni.showToast({title:e.message,icon:'none'})}
}
function copyPhone(phone?:string){
  if(!phone||phone==='未填写手机号'){uni.showToast({title:'该用户未填写手机号',icon:'none'});return}
  uni.setClipboardData({data:phone,success:()=>uni.showToast({title:'已复制：'+phone,icon:'success'})})
}
function goOrder(id:number){uni.navigateTo({url:'/pages/order-detail/index?id='+id})}
async function resolve(id:number){
  if(!results[id]){uni.showToast({title:'请输入处理结果',icon:'none'});return}
  try{
    await resolveDispute(id,results[id])
    const item=list.value.find(d=>d.dispute.id===id)
    if(item?.order){
      uni.setStorageSync('lastOrderUpdate',JSON.stringify({order:{...item.order,status:'DISPUTE_RESOLVED'},expiresAt:Date.now()+30000}))
    }
    uni.showToast({title:'已处理',icon:'success'});results[id]='';load()
  }catch(e:any){uni.showToast({title:e.message,icon:'error'})}
}
onMounted(()=>load())
</script>
<style scoped>
.page{background:#F5F5F5;min-height:100vh;padding-bottom:60rpx}
.top-bar{padding:20rpx 30rpx;background:#FFF}.title{font-size:32rpx;font-weight:700}
.empty{text-align:center;padding:200rpx 0;color:#999}
.card{margin:16rpx 24rpx;background:#FFF;border-radius:16rpx;padding:24rpx}
.card-head{display:flex;justify-content:space-between;margin-bottom:12rpx}
.card-id{font-size:24rpx;color:#999}
.card-status{font-size:22rpx;padding:4rpx 14rpx;border-radius:8rpx;color:#FFF}
.card-status.active{background:#FF6B6B}.card-status.resolved{background:#34C759}
.card-reason{display:block;font-size:28rpx;color:#333;margin-bottom:14rpx;line-height:40rpx}

.section-label{display:block;font-size:24rpx;color:#999;font-weight:600;margin:16rpx 0 10rpx}
.order-info{background:#F8F8F8;border-radius:12rpx;padding:18rpx 20rpx;margin-bottom:6rpx}
.order-row{display:flex;justify-content:space-between;padding:8rpx 0;border-bottom:1rpx solid #EEE;gap:20rpx}
.order-row:last-child{border-bottom:none}
.olabel{font-size:24rpx;color:#888;flex-shrink:0}
.ovalue{font-size:24rpx;color:#333;text-align:right;word-break:break-all}
.ovalue.fee{color:#FF9500;font-weight:700}
.order-detail-btn{text-align:right;margin-top:12rpx;font-size:24rpx;color:#FF9500}

.contact-section{margin-top:6rpx}
.contact-row{display:flex;gap:14rpx}
.contact-card{flex:1;border-radius:12rpx;padding:18rpx 16rpx}
.contact-card.student{background:#E3F2FD}
.contact-card.runner{background:#FFF3E0}
.contact-role{display:block;font-size:22rpx;color:#888;margin-bottom:6rpx}
.contact-name{display:block;font-size:28rpx;color:#333;font-weight:600;margin-bottom:6rpx}
.contact-phone{display:block;font-size:26rpx;color:#1976D2;padding:8rpx 0}

.card-result{display:block;font-size:24rpx;color:#34C759;margin-top:10rpx}
.card-actions{display:flex;gap:16rpx;align-items:center;margin-top:16rpx;flex-wrap:wrap}
.preset-row{width:100%;display:flex;gap:12rpx;flex-wrap:wrap}
.preset{padding:10rpx 16rpx;background:#F5F5F5;color:#333;border-radius:12rpx;font-size:22rpx}
.preset.danger{background:#FFF1F0;color:#FF6B6B}.preset.warn{background:#FFF8E1;color:#FF9500}
.res-input{flex:1;height:64rpx;background:#F8F8F8;border-radius:10rpx;padding:0 16rpx;font-size:24rpx}
.res-btn{padding:12rpx 24rpx;background:#FFC300;color:#333;border-radius:12rpx;font-size:24rpx;font-weight:600;flex-shrink:0}
</style>
