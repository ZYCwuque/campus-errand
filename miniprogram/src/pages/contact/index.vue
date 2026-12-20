<template>
  <view class="page">
    <view class="header-card">
      <text class="hc-icon">💬</text>
      <text class="hc-title">联系客服</text>
      <text class="hc-desc">管理员会尽快回复您的消息</text>
    </view>

    <view class="section">
      <text class="sec-title">发送消息</text>
      <textarea v-model="msg" class="msg-input" placeholder="请输入您的问题或建议..." />
      <view class="msg-type-row">
        <text class="type-label">问题类型</text>
        <picker :value="typeIdx" :range="types" @change="onType"><text class="picker-val">{{types[typeIdx]}}</text></picker>
      </view>
      <view class="send-btn" :class="{disabled:sending}" @tap="sendMsg">{{sending?'发送中...':'发送消息'}}</view>
    </view>

    <view class="section">
      <text class="sec-title">已发送消息</text>
      <view v-if="messages.length===0" class="empty"><text>暂无消息记录</text></view>
      <view v-for="(m,i) in messages" :key="i" class="msg-card">
        <view class="msg-head"><text class="msg-type-tag">{{m.type}}</text><text class="msg-time">{{m.time}}</text></view>
        <text class="msg-body">{{m.content}}</text>
        <text v-if="m.reply" class="msg-reply">管理员回复：{{m.reply}}</text>
      </view>
    </view>

    <view class="section">
      <text class="sec-title">常见问题</text>
      <view v-for="faq in faqs" :key="faq.q" class="faq-item" @tap="expandFaq=expandFaq===faq.q?'':faq.q">
        <view class="faq-q"><text>{{faq.q}}</text><text class="faq-arrow">{{expandFaq===faq.q?'▴':'▾'}}</text></view>
        <text v-if="expandFaq===faq.q" class="faq-a">{{faq.a}}</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { contactAdmin } from '../../api/index'
const msg=ref(''); const typeIdx=ref(0); const expandFaq=ref(''); const sending=ref(false)
const types=['订单问题','支付问题','投诉建议','功能咨询','其他']
const messages=ref<Array<{type:string,content:string,time:string,reply?:string}>>([])

const faqs=[
  {q:'如何发布跑腿任务？',a:'登录后进入首页，选择帮取送/帮我买/帮个忙，填写取件地址、收件地址和报酬金额后发布即可。'},
  {q:'如何取消订单？',a:'在"我的订单"中找到待接单的订单，进入详情页点击"取消订单"按钮。'},
  {q:'订单超时了怎么办？',a:'系统会自动处理超时订单，超时未接单的订单会自动取消并退款。已接单超时会标记并影响跑腿员信用分。'},
  {q:'信用分被扣了怎么恢复？',a:'每完成一单可获得信用分奖励，好评也会增加信用分。系统每日自动恢复一定信用分。'},
  {q:'如何联系管理员？',a:'直接在本页面发送消息即可。管理员会在消息中心收到您的消息并尽快回复。'},
]

function onType(e:any){typeIdx.value=e.detail.value}
async function sendMsg(){
  if(!msg.value.trim()){uni.showToast({title:'请输入消息内容',icon:'none'});return}
  if(sending.value)return
  sending.value=true
  const type=types[typeIdx.value]
  const content=msg.value
  try{
    await contactAdmin({type,content})
    messages.value.unshift({type,content,time:new Date().toLocaleString()})
    uni.showToast({title:'消息已发送给管理员',icon:'success'})
    msg.value=''
  }catch(e:any){
    uni.showToast({title:e.message||'发送失败，请稍后重试',icon:'error'})
  }finally{
    sending.value=false
  }
}
</script>

<style scoped>
.page{background:#F5F5F5;min-height:100vh;padding-bottom:80rpx}
.header-card{background:linear-gradient(135deg,#FFC300,#FFB000);margin:20rpx 24rpx;border-radius:24rpx;padding:48rpx;text-align:center}
.hc-icon{font-size:72rpx;display:block;margin-bottom:12rpx}
.hc-title{font-size:36rpx;font-weight:800;color:#333;display:block}
.hc-desc{font-size:24rpx;color:#666;margin-top:8rpx;display:block}
.section{margin:0 24rpx 20rpx;background:#FFF;border-radius:20rpx;padding:28rpx}
.sec-title{font-size:28rpx;font-weight:700;color:#333;display:block;margin-bottom:18rpx}
.msg-input{width:100%;height:180rpx;background:#F8F8F8;border-radius:12rpx;padding:20rpx;font-size:26rpx;box-sizing:border-box}
.msg-type-row{display:flex;align-items:center;justify-content:space-between;padding:18rpx 0}
.type-label{font-size:26rpx;color:#666}
.picker-val{font-size:26rpx;color:#333}
.send-btn{text-align:center;padding:20rpx;background:linear-gradient(135deg,#FFC300,#FFB000);border-radius:40rpx;font-size:28rpx;font-weight:700;color:#333}
.empty{text-align:center;padding:40rpx;color:#999;font-size:24rpx}
.msg-card{background:#F8F8F8;border-radius:12rpx;padding:18rpx;margin-bottom:12rpx}
.msg-head{display:flex;justify-content:space-between;margin-bottom:8rpx}
.msg-type-tag{font-size:22rpx;color:#FF9500;background:#FFF3E0;padding:2rpx 12rpx;border-radius:6rpx}
.msg-time{font-size:20rpx;color:#CCC}
.msg-body{display:block;font-size:26rpx;color:#333;line-height:38rpx}
.msg-reply{display:block;margin-top:10rpx;padding:12rpx;background:#FFF8E1;border-radius:8rpx;font-size:24rpx;color:#666}
.faq-item{padding:16rpx 0;border-bottom:1rpx solid #F5F5F5}
.faq-item:last-child{border-bottom:none}
.faq-q{display:flex;justify-content:space-between;align-items:center;font-size:26rpx;color:#333}
.faq-arrow{font-size:28rpx;color:#CCC}
.faq-a{display:block;font-size:24rpx;color:#666;line-height:38rpx;margin-top:10rpx;padding-left:0}
.send-btn.disabled{opacity:.5;pointer-events:none}
</style>
