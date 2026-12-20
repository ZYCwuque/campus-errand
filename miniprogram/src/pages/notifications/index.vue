<template>
  <view class="page">
    <view class="top-bar"><text class="title">消息中心</text><text v-if="unread>0" class="read-all" @tap="readAll">全部已读</text></view>
    <view v-if="list.length===0" class="empty"><text>暂无消息</text></view>
    <view v-for="n in list" :key="n.id" class="msg-card" :class="{unread:n.isRead===0}" @tap="onRead(n)">
      <view class="msg-head"><text class="msg-title">{{n.title}}</text><text v-if="n.isRead===0" class="unread-dot"></text></view>
      <text class="msg-body">{{n.content}}</text>
      <text class="msg-time">{{n.createTime}}</text>
    </view>
  </view>
</template>
<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { fetchNotifications, fetchNotificationUnreadCount, readNotification, readAllNotifications } from '../../api/index'
import type { NotificationItem } from '../../api/types'
const list=ref<NotificationItem[]>([]); const unread=ref(0)
async function load(){try{list.value=(await fetchNotifications()).records;const r=await fetchNotificationUnreadCount();unread.value=r.count}catch(e:any){}}
async function onRead(n:NotificationItem){if(n.isRead===0){try{await readNotification(n.id);n.isRead=1;unread.value--}catch(e:any){}}}
async function readAll(){try{await readAllNotifications();list.value.forEach(n=>n.isRead=1);unread.value=0}catch(e:any){}}
onMounted(()=>load())
</script>
<style scoped>
.page{background:#F5F5F5;min-height:100vh}
.top-bar{display:flex;justify-content:space-between;align-items:center;padding:20rpx 30rpx;background:#FFF}
.title{font-size:32rpx;font-weight:700}
.read-all{font-size:26rpx;color:#FFC300}
.empty{text-align:center;padding:200rpx 0;color:#999}
.msg-card{margin:12rpx 24rpx;background:#FFF;border-radius:16rpx;padding:24rpx}
.msg-card.unread{background:#FFF8E1}
.msg-head{display:flex;align-items:center;gap:10rpx;margin-bottom:10rpx}
.msg-title{font-size:28rpx;font-weight:600}
.unread-dot{width:14rpx;height:14rpx;background:#FF6B6B;border-radius:7rpx}
.msg-body{display:block;font-size:26rpx;color:#666;line-height:38rpx}
.msg-time{display:block;font-size:22rpx;color:#999;margin-top:8rpx}
</style>
