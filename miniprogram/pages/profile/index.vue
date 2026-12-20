﻿﻿<template>
  <view class="profile-page">
    <view class="user-header">
      <view class="user-avatar"><text class="avat">{{roleIcon}}</text></view>
      <view class="user-detail" v-if="user">
        <text class="user-name">{{displayName(user)}}</text>
        <view class="user-sub"><text class="verified">✓</text><text class="role-badge" :class="'badge-'+role">{{roleLabel}}</text><text class="verified-text">· 已认证</text></view>
      </view>
      <view v-else class="user-detail" @tap="goLogin"><text class="user-name">点击登录</text><text class="hint">登录后享受更多服务</text></view>
      <text class="arr" @tap="openEditProfile">›</text>
    </view>

    <!-- 学生资产 -->
    <view v-if="role==='STUDENT'" class="assets-row two">
      <view class="asset" @tap="goWallet"><text class="al">余额(元)</text><text class="av">{{(user?.walletBalance||0).toFixed(2)}}</text><text class="ah">充值/提现 ›</text></view>
      <view class="asset" @tap="goCredit"><text class="al">信用分</text><text class="av" :class="creditClass">{{user?.creditScore||100}}</text><text class="ah">明细 ›</text></view>
    </view>

    <!-- 跑腿员资产 -->
    <view v-if="role==='RUNNER'" class="assets-row three">
      <view class="asset" @tap="goWallet"><text class="al">余额(元)</text><text class="av">{{(user?.walletBalance||0).toFixed(2)}}</text><text class="ah">提现 ›</text></view>
      <view class="asset" @tap="goCredit"><text class="al">信用分</text><text class="av" :class="creditClass">{{user?.creditScore||100}}</text><text class="ah">明细 ›</text></view>
      <view class="asset" @tap="goCompleted"><text class="al">完成单</text><text class="av">{{completedCount}}</text><text class="ah">查看 ›</text></view>
    </view>

    <!-- 管理员资产 -->
    <view v-if="role==='ADMIN'" class="assets-row three">
      <view class="asset" @tap="goDisputes"><text class="al">待处理投诉</text><text class="av warn">{{dash.disputeCount||0}}</text><text class="ah">处理 ›</text></view>
      <view class="asset" @tap="goUsers"><text class="al">平台用户</text><text class="av">{{dash.userCount||0}}</text><text class="ah">管理 ›</text></view>
      <view class="asset" @tap="goAudit"><text class="al">总订单</text><text class="av">{{dash.orderCount||0}}</text><text class="ah">审计 ›</text></view>
    </view>

    <!-- 功能入口 -->
    <view class="func-section"><text class="sec-title">{{role==='ADMIN'?'管理功能':'常用功能'}}</text>
      <view class="func-grid">
        <view v-for="f in functions" :key="f.key" class="func-item" @tap="onFunc(f)">
          <view class="func-icon-box" :class="'fi-'+role">
            <text class="func-icon">{{f.icon}}</text>
            <view v-if="f.key==='notifications' && unreadCount>0" class="unread-dot"></view>
            <view v-if="f.key==='disputes' && pendingDisputeCount>0" class="unread-dot"></view>
          </view>
          <text class="func-label">{{f.label}}</text>
        </view>
      </view>
    </view>

    <!-- 规则/提醒卡片 -->
    <view class="tip-card" :class="'tip-'+role">
      <text class="tip-title">{{roleTip.title}}</text>
      <text class="tip-body">{{roleTip.body}}</text>
    </view>

    <view v-if="user" class="logout-btn" @tap="handleLogout">退出登录</view>
    <view class="safe-bottom"></view>

    <!-- 编辑个人信息弹窗 -->
    <view v-if="showEditProfile" class="modal-mask" @tap="showEditProfile=false">
      <view class="modal-card" @tap.stop>
        <text class="modal-title">编辑个人信息</text>
        <view class="form-row"><text class="fl">昵称</text><input class="fi" v-model="editForm.nickname" placeholder="请输入昵称" /></view>
        <view class="form-row"><text class="fl">手机号</text><input class="fi" v-model="editForm.phone" placeholder="请输入手机号" /></view>
        <view v-if="role==='STUDENT'" class="form-row"><text class="fl">学号</text><input class="fi" v-model="editForm.studentNo" placeholder="请输入学号" /></view>
        <view class="modal-actions">
          <text class="modal-cancel" @tap="showEditProfile=false">取消</text>
          <text class="modal-confirm" @tap="saveProfile">保存</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { fetchOrders, fetchDashboard, fetchUser, fetchNotificationUnreadCount, updateProfile } from '../../api/index'
import type { Dashboard, LoginUser } from '../../api/types'
import { displayName } from '../../utils/format'

const user=ref<LoginUser|null>(null)
const dash=ref<Partial<Dashboard>>({})
const completedCount=ref(0)
const unreadCount=ref(0)
const pendingDisputeCount=ref(0)
const showEditProfile=ref(false)
const editForm=reactive({nickname:'',phone:'',studentNo:''})

const role=computed(()=>user.value?.role||'STUDENT')
const roleLabel=computed(()=>({STUDENT:'学生',RUNNER:'跑腿员',ADMIN:'管理员'}[role.value]||'学生'))
const roleIcon=computed(()=>role.value==='RUNNER'?'🏃':role.value==='ADMIN'?'⚙️':'👤')
const creditClass=computed(()=>{const s=user.value?.creditScore||100;return s>=80?'good':s>=60?'warn':'bad'})

const functions=computed(()=>{
  if(role.value==='RUNNER')return[
    {label:'任务大厅',icon:'📦',key:'pool'},{label:'钱包提现',icon:'💰',key:'wallet'},
    {label:'联系客服',icon:'💬',key:'service'},{label:'关于跑腿',icon:'ℹ️',key:'about'},{label:'消息中心',icon:'🔔',key:'notifications'},
  ]
  if(role.value==='ADMIN')return[
    {label:'数据统计',icon:'📊',key:'stats'},{label:'订单管理',icon:'📦',key:'orders'},{label:'投诉处理',icon:'⚠️',key:'disputes'},{label:'用户管理',icon:'👥',key:'users'},
    {label:'发布公告',icon:'📢',key:'announcements'},{label:'消息中心',icon:'🔔',key:'notifications'},
  ]
  return[
    {label:'联系客服',icon:'💬',key:'service'},
    {label:'关于跑腿',icon:'ℹ️',key:'about'},{label:'消息中心',icon:'🔔',key:'notifications'},
  ]
})

const roleTip=computed(()=>{
  if(role.value==='RUNNER')return{title:'接单规则',body:'信用分≥60、未完成订单<3、无投诉中订单，即可继续接单。1对1急送为专属履约，接急送前必须没有其他未完成单，急送完成前不能再接单。'}
  if(role.value==='ADMIN')return{title:'治理提醒',body:'优先处理投诉订单和超时订单。定期查看和用户状态，保障平台秩序。'}
  return{title:'下单提醒',body:'发布任务会冻结对应金额，确认完成后结算给跑腿员。取消订单将全额退款。'}
})

function loadUser(){
  const c=uni.getStorageSync('currentUser')
  if(c){try{user.value=JSON.parse(c) as LoginUser}catch(e){}}
}
async function loadData(){
  if(user.value?.id){try{const fresh=await fetchUser(user.value.id);user.value=fresh;uni.setStorageSync('currentUser',JSON.stringify(fresh))}catch(e){}}
  if(role.value==='RUNNER'){try{const r=await fetchOrders({page:1,size:50});completedCount.value=r.records.filter(o=>o.runnerId===user.value?.id&&o.status==='COMPLETED').length}catch(e){}}
  if(role.value==='ADMIN'){try{dash.value=await fetchDashboard();pendingDisputeCount.value=dash.value.disputeCount||0}catch(e){}}
  try { const res = await fetchNotificationUnreadCount(); unreadCount.value = res.count || 0 } catch (e) {}
}

function goLogin(){uni.reLaunch({url:'/pages/login/index'})}
function goWallet(){uni.navigateTo({url:'/pages/wallet/index'})}
function goOrders(){uni.switchTab({url:'/pages/my-orders/index'})}
function goCredit(){uni.navigateTo({url:'/pages/credit-logs/index'})}
function goCompleted(){uni.setStorageSync('myOrdersMode','done');uni.switchTab({url:'/pages/my-orders/index'})}
function goDisputes(){uni.navigateTo({url:'/pages/disputes/index'})}
function goUsers(){uni.navigateTo({url:'/pages/users/index'})}
function goAudit(){uni.setStorageSync('myOrdersMode','all');uni.switchTab({url:'/pages/my-orders/index'})}
function onFunc(f:{key:string;label:string}){
  if(f.key==='orders'||f.key==='running'||f.key==='pool')return goOrders()
  if(f.key==='wallet')return goWallet()
  if(f.key==='notifications'){uni.navigateTo({url:'/pages/notifications/index'});return}
  if(f.key==='disputes'){uni.navigateTo({url:'/pages/disputes/index'});return}
  if(f.key==='users'){uni.navigateTo({url:'/pages/users/index'});return}
  if(f.key==='announcements'){uni.navigateTo({url:'/pages/announcements/index'});return}
  if(f.key==='stats'){uni.navigateTo({url:'/pages/stats/index'});return}
  if(f.key==='service'){uni.navigateTo({url:'/pages/contact/index'});return}
  if(f.key==='address'){uni.navigateTo({url:'/pages/addresses/index'});return}
  if(f.key==='credit'){uni.navigateTo({url:'/pages/credit-logs/index'});return}
  if(f.key==='invoice'){uni.switchTab({url:'/pages/my-orders/index'});return}
  if(f.key==='feedback'){uni.navigateTo({url:'/pages/contact/index'});return}
  if(f.key==='about'){uni.showModal({title:'关于校园跑腿',content:'校园跑腿代取系统 v1.0\n\n专为高校学生打造的便捷跑腿服务平台。\n支持快递代取、食堂代买、物品代购等服务。\n\n猎豹跑腿，快速送达！',showCancel:false});return}
  uni.showToast({title:f.label+' 功能开发中',icon:'none'})
}

function openEditProfile(){
  if(!user.value)return
  editForm.nickname=user.value.nickname||''
  editForm.phone=user.value.phone||''
  editForm.studentNo=user.value.studentNo||''
  showEditProfile.value=true
}
async function saveProfile(){
  if(!user.value||!editForm.nickname.trim()){uni.showToast({title:'昵称不能为空',icon:'none'});return}
  try{
    const updated=await updateProfile(user.value.id,{nickname:editForm.nickname.trim(),phone:editForm.phone.trim()||undefined,studentNo:editForm.studentNo.trim()||undefined})
    user.value=updated
    uni.setStorageSync('currentUser',JSON.stringify(updated))
    uni.showToast({title:'个人信息已更新',icon:'success'})
    showEditProfile.value=false
  }catch(e:any){uni.showToast({title:e.message||'保存失败',icon:'error'})}
}
function handleLogout(){
  uni.showModal({title:'退出登录',content:'确定要退出登录吗？',success:(res)=>{if(res.confirm){uni.removeStorageSync('currentUser');uni.removeStorageSync('token');user.value=null;uni.reLaunch({url:'/pages/login/index'})}}})
}

onMounted(()=>{loadUser();loadData()})
onShow(()=>{loadUser();loadData()})
</script>

<style lang="scss" scoped>
.profile-page{background:#F5F5F5;min-height:100vh}
.user-header{display:flex;align-items:center;padding:40rpx 30rpx;background:#FFF;gap:24rpx}
.user-avatar{width:100rpx;height:100rpx;border-radius:50rpx;background:#F0F0F0;display:flex;align-items:center;justify-content:center}
.avat{font-size:50rpx}
.user-detail{flex:1;display:flex;flex-direction:column;gap:6rpx}
.user-name{font-size:34rpx;font-weight:700;color:#333}
.user-sub{display:flex;align-items:center;gap:8rpx}
.verified{width:28rpx;height:28rpx;background:#34C759;border-radius:14rpx;color:#FFF;font-size:16rpx;display:flex;align-items:center;justify-content:center}
.role-badge{font-size:22rpx;padding:2rpx 12rpx;border-radius:10rpx}
.badge-STUDENT{background:#E3F2FD;color:#1976D2}
.badge-RUNNER{background:#FFF3E0;color:#E65100}
.badge-ADMIN{background:#FCE4EC;color:#C62828}
.verified-text{font-size:22rpx;color:#999}
.hint{font-size:24rpx;color:#999}
.arr{font-size:36rpx;color:#CCC}

.assets-row{display:flex;gap:14rpx;margin:20rpx 24rpx}
.assets-row.two .asset{flex:1}
.assets-row.three .asset{flex:1}
.asset{flex:1;background:#FFF;border-radius:20rpx;padding:24rpx;display:flex;flex-direction:column;gap:10rpx}
.al{font-size:24rpx;color:#999}.av{font-size:38rpx;font-weight:800;color:#333}.av.warn{color:#FF9500}.av.good{color:#34C759}.av.bad{color:#FF6B6B}
.ah{font-size:22rpx;color:#FF9500;font-weight:600;background:#FFF8E1;padding:10rpx 16rpx;border-radius:10rpx;display:inline-block;text-align:center}

.func-section{margin:0 24rpx 20rpx;padding:28rpx;background:#FFF;border-radius:20rpx}
.sec-title{font-size:30rpx;font-weight:700;color:#333;display:block;margin-bottom:24rpx}
.func-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:24rpx 0}
.func-item{display:flex;flex-direction:column;align-items:center;gap:12rpx}
.func-icon-box{width:80rpx;height:80rpx;border-radius:20rpx;display:flex;align-items:center;justify-content:center;position:relative}
.unread-dot{position:absolute;top:6rpx;right:6rpx;width:16rpx;height:16rpx;border-radius:8rpx;background:#FF3B30;border:2rpx solid #FFF}
.fi-STUDENT{background:#F5F5F5}.fi-RUNNER{background:#FFF8E1}.fi-ADMIN{background:#E8EAF6}
.func-icon{font-size:34rpx}
.func-label{font-size:22rpx;color:#666}

.tip-card{margin:0 24rpx 20rpx;padding:24rpx;border-radius:20rpx}
.tip-STUDENT{background:#E3F2FD}.tip-RUNNER{background:#FFF3E0}.tip-ADMIN{background:#FCE4EC}
.tip-title{display:block;font-size:26rpx;font-weight:700;color:#333;margin-bottom:8rpx}
.tip-body{display:block;font-size:24rpx;color:#666;line-height:38rpx}

.logout-btn{display:flex;justify-content:center;margin:20rpx 24rpx;padding:24rpx;background:#FFF;border-radius:24rpx;font-size:28rpx;color:#FF6B6B}
.safe-bottom{height:120rpx}
/* 编辑弹窗 */
.modal-mask{position:fixed;top:0;left:0;right:0;bottom:0;background:rgba(0,0,0,.4);display:flex;align-items:center;justify-content:center;z-index:100}
.modal-card{width:580rpx;background:#FFF;border-radius:24rpx;padding:36rpx}
.modal-title{font-size:32rpx;font-weight:700;text-align:center;display:block;margin-bottom:28rpx;color:#333}
.form-row{display:flex;align-items:center;padding:16rpx 0;border-bottom:1rpx solid #F5F5F5;gap:20rpx}
.fl{font-size:26rpx;color:#888;flex-shrink:0;width:100rpx}
.fi{flex:1;font-size:26rpx;color:#333;text-align:right;height:56rpx}
.modal-actions{display:flex;justify-content:flex-end;gap:30rpx;margin-top:30rpx}
.modal-cancel{font-size:28rpx;color:#999;padding:10rpx 20rpx}
.modal-confirm{font-size:28rpx;color:#FFC300;font-weight:700;padding:10rpx 20rpx}
</style>
