<template>
  <view class="page">
    <view class="top-bar"><text class="title">公告管理</text><text class="add-btn" @tap="showAdd=true">+ 发布</text></view>
    <scroll-view scroll-y class="scroll-area" refresher-enabled :refresher-triggered="refreshing" @refresherrefresh="onRefresh">
    <view v-if="list.length===0" class="empty"><text>暂无公告</text></view>
    <view v-for="a in list" :key="a.id" class="card">
      <view class="card-head"><text class="card-title">{{a.title}}</text><text class="card-date">{{a.createTime}}</text></view>
      <text class="card-body">{{a.content}}</text>
    </view>

    </scroll-view>

    <view v-if="showAdd" class="modal" @tap="showAdd=false"><view class="modal-box" @tap.stop>
      <text class="modal-title">发布公告</text>
      <input v-model="form.title" placeholder="公告标题" class="m-input"/>
      <textarea v-model="form.content" placeholder="公告内容" class="m-textarea"/>
      <view class="modal-btns"><text @tap="showAdd=false">取消</text><text class="ok" @tap="publish">发布</text></view>
    </view></view>
  </view>
</template>
<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { fetchAnnouncements, createAnnouncement } from '../../api/index'
import type { Announcement } from '../../api/types'
const list=ref<Announcement[]>([]); const showAdd=ref(false); const refreshing=ref(false)
const form=reactive({title:'',content:''})
async function load(){try{list.value=await fetchAnnouncements()}catch(e:any){list.value=[];uni.showToast({title:'加载失败，下拉刷新重试',icon:'none'})}}
async function publish(){
  if(!form.title){uni.showToast({title:'请输入标题',icon:'none'});return}
  try{await createAnnouncement({title:form.title,content:form.content,visible:1});uni.showToast({title:'发布成功',icon:'success'});showAdd.value=false;form.title='';form.content='';load()}catch(e:any){uni.showToast({title:e.message,icon:'error'})}
}
function onRefresh(){refreshing.value=true;load().finally(()=>refreshing.value=false)}
onMounted(()=>load())
</script>
<style scoped>
.page{background:#F5F5F5;min-height:100vh}
.top-bar{display:flex;justify-content:space-between;align-items:center;padding:20rpx 30rpx;background:#FFF}
.title{font-size:32rpx;font-weight:700}.add-btn{color:#FFC300;font-size:28rpx;font-weight:600}
.empty{text-align:center;padding:200rpx 0;color:#999}
.card{margin:16rpx 24rpx;background:#FFF;border-radius:16rpx;padding:24rpx}
.card-head{display:flex;justify-content:space-between;margin-bottom:12rpx}
.card-title{font-size:28rpx;font-weight:600}.card-date{font-size:22rpx;color:#999}
.card-body{font-size:26rpx;color:#666;line-height:40rpx}
.modal{position:fixed;top:0;left:0;right:0;bottom:0;background:rgba(0,0,0,.4);display:flex;align-items:center;justify-content:center;z-index:200}
.modal-box{width:600rpx;background:#FFF;border-radius:20rpx;padding:36rpx}
.modal-title{font-size:30rpx;font-weight:700;text-align:center;display:block;margin-bottom:24rpx}
.m-input{width:100%;height:72rpx;background:#F8F8F8;border-radius:12rpx;padding:0 20rpx;margin-bottom:16rpx;font-size:26rpx;box-sizing:border-box}
.m-textarea{width:100%;height:200rpx;background:#F8F8F8;border-radius:12rpx;padding:20rpx;font-size:26rpx;box-sizing:border-box}
.modal-btns{display:flex;justify-content:flex-end;gap:30rpx;margin-top:20rpx;font-size:28rpx}
.modal-btns .ok{color:#FFC300;font-weight:700}
</style>
