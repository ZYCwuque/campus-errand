<template>
  <view class="orders-page">
    <view class="top-bar">
      <view class="filter-drop" @tap="showFilter=!showFilter"><text>{{activeFilterLabel}}</text><text class="arrow">▾</text></view>
      <text v-if="role==='ADMIN'" class="top-action" @tap="topAction">数据总览</text>
    </view>

    <!-- 角色模式切换 -->
    <view class="mode-tabs">
      <view v-for="m in roleModes" :key="m.value" class="mode-tab" :class="{active:activeMode===m.value}" @tap="switchMode(m.value)">{{m.label}}</view>
    </view>

    <view v-if="showFilter" class="filter-panel">
      <view v-for="opt in filterOptions" :key="opt.value" class="f-opt" :class="{active:statusFilter===opt.value}" @tap="onFilterSelect(opt.value)">{{opt.label}}</view>
    </view>

    <view class="search-bar"><text class="search-icon">🔍</text><input class="search-input" v-model="searchText" :placeholder="searchPlaceholder" placeholder-style="color:#CCC" confirm-type="search" @confirm="onSearch"/></view>

    <scroll-view scroll-y class="order-list" refresher-enabled :refresher-triggered="refreshing" @refresherrefresh="onRefresh">
      <view v-if="filteredList.length===0&&!loading" class="empty-section">
        <text class="empty-big">🐆</text>
        <text class="empty-title">{{emptyTitle}}</text>
        <text class="empty-sub">{{emptySub}}</text>
        <view v-if="role==='STUDENT'" class="empty-btn" @tap="goHome">去下单</view>
        <view v-if="role==='RUNNER'" class="empty-btn" @tap="goHome">去抢单</view>
      </view>

      <view v-for="o in filteredList" :key="o.id" class="order-card" :class="{'express-card': isExpressOrder(o)}" @tap="goDetail(o.id)">
        <view v-if="isExpressOrder(o)" class="express-strip">⚡ 1对1急送 · 跑腿员需专心履约</view>
        <view class="card-head"><text class="card-no">{{o.orderNo}}</text><view class="tag-group"><text v-if="isExpressOrder(o)" class="express-tag">急送</text><text v-if="o.isTimeout===1" class="timeout-tag">超时</text><text class="status-tag" :class="'s-'+statusType(o.status,o,ctx)">{{statusText(o.status,o,ctx)}}</text></view></view>
        <text class="card-title">{{o.title}}</text>
        <view class="card-info">
          <view class="addr-line"><text class="addr-dot pickup">取</text><text class="addr-content">{{o.pickupAddress || '暂无取件地址'}}</text></view>
          <view class="addr-line"><text class="addr-dot delivery">收</text><text class="addr-content">{{o.deliveryAddress || '暂无送达地址'}}</text></view>
        </view>
        <view class="card-foot"><text class="fee">¥{{Number(o.fee).toFixed(2)}}</text><text class="time">{{formatDate(o.createTime)}}</text></view>
      </view>
      <view v-if="loading" class="loading-more">加载中...</view>
    </scroll-view>

    <view v-if="role!=='ADMIN'" class="promo-bar" @tap="goHome">
      <text>🐆</text><view class="promo-texts"><text class="pt">{{role==='RUNNER'?'空闲就接单 用校园跑腿':'在忙走不开 用校园跑腿'}}</text><text class="ps">{{role==='RUNNER'?'抢单大厅·履约结算·信用管理':'送文件·取快递·送礼品·送生鲜'}}</text></view>
      <view class="promo-btn">{{role==='RUNNER'?'去接单':'去下单'}}</view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { fetchOrders, fetchOrderDetail } from '../../api/index'
import type { ErrandOrder, LoginUser } from '../../api/types'
import { statusOptions } from '../../utils/constants'
import { statusText, statusType } from '../../utils/orderStatus'
import { formatDate } from '../../utils/format'

const orders=ref<ErrandOrder[]>([])
const user=ref<LoginUser|null>(null)
const statusFilter=ref(''); const searchText=ref(''); const showFilter=ref(false)
const refreshing=ref(false); const loading=ref(false); const activeMode=ref('')
const ctx=ref({currentUserId:0})
function isExpressOrder(order: ErrandOrder) {
  return order.type === 'EXPRESS' || order.isUrgent === 1
}

const role=computed(()=>user.value?.role||'STUDENT')
const uid=computed(()=>user.value?.id||0)
const filterOptions=[{label:'全部状态',value:''},...statusOptions]
const activeFilterLabel=computed(()=>filterOptions.find(o=>o.value===statusFilter.value)?.label||'全部状态')

const roleModes=computed(()=>{
  if(role.value==='RUNNER')return[{label:'可抢任务',value:'pool'},{label:'我的履约',value:'running'},{label:'已结算',value:'done'}]
  if(role.value==='ADMIN')return[{label:'全部订单',value:'all'},{label:'待接单',value:'pending'},{label:'履约中',value:'active'}]
  return[{label:'进行中',value:'active'},{label:'已完成',value:'done'}]
})

const searchPlaceholder=computed(()=>role.value==='ADMIN'?'搜索订单号/地址/标题':'搜索订单信息')

const roleFiltered=computed(()=>{
  const list=orders.value
  if(role.value==='RUNNER'){
    if(activeMode.value==='pool')return list.filter(o=>o.status==='PENDING'&&o.requesterId!==uid.value)
    if(activeMode.value==='running')return list.filter(o=>o.runnerId===uid.value&&['ACCEPTED','PICKED_UP','DELIVERED','DISPUTED'].includes(o.status))
    return list.filter(o=>o.runnerId===uid.value&&['COMPLETED','CANCELED','DISPUTE_RESOLVED'].includes(o.status))
  }
  if(role.value==='ADMIN'){
    if(activeMode.value==='pending')return list.filter(o=>o.status==='PENDING')
    if(activeMode.value==='active')return list.filter(o=>['ACCEPTED','PICKED_UP','DELIVERED','DISPUTED','DISPUTE_RESOLVED'].includes(o.status))
    return list
  }
  if(activeMode.value==='active')return list.filter(o=>o.requesterId===uid.value&&!['COMPLETED','CANCELED','DISPUTE_RESOLVED'].includes(o.status))
  return list.filter(o=>o.requesterId===uid.value&&['COMPLETED','CANCELED','DISPUTE_RESOLVED'].includes(o.status))
})

const filteredList=computed(()=>{
  let list=roleFiltered.value
  if(statusFilter.value)list=list.filter(o=>o.status===statusFilter.value)
  if(searchText.value){const kw=searchText.value.toLowerCase();list=list.filter(o=>o.title?.includes(kw)||o.pickupAddress?.includes(kw)||o.deliveryAddress?.includes(kw)||o.orderNo?.includes(kw))}
  return list
})

const emptyTitle=computed(()=>{
  if(role.value==='RUNNER')return activeMode.value==='pool'?'暂无可用任务':'暂无匹配订单'
  if(role.value==='ADMIN')return '暂无平台订单数据'
  return '暂无订单'
})
const emptySub=computed(()=>role.value==='STUDENT'?'快去下单吧':role.value==='RUNNER'?'稍后刷新任务大厅':'等待用户发布任务')

function switchMode(v:string){activeMode.value=v}
function onFilterSelect(v:string){statusFilter.value=v;showFilter.value=false}
function resetDefaultMode(){
  const preferred = uni.getStorageSync('myOrdersMode')
  if (preferred) {
    activeMode.value = preferred
    uni.removeStorageSync('myOrdersMode')
    return
  }
  activeMode.value=role.value==='RUNNER'?'running':role.value==='ADMIN'?'all':'active'
}

function mergeLastAcceptedOrder(){
  if(role.value!=='RUNNER')return
  const raw=uni.getStorageSync('lastAcceptedOrder')
  if(!raw)return
  try{
    const cached=JSON.parse(raw)
    if(!cached?.order||Date.now()>cached.expiresAt){uni.removeStorageSync('lastAcceptedOrder');return}
    if(cached.order.runnerId!==uid.value)return
    if(orders.value.some(o=>o.id===cached.order.id)){uni.removeStorageSync('lastAcceptedOrder');return}
    orders.value=[cached.order,...orders.value]
  }catch(e){uni.removeStorageSync('lastAcceptedOrder')}
}

function mergeLastOrderUpdate(){
  const raw=uni.getStorageSync('lastOrderUpdate')
  if(!raw)return
  try{
    const cached=JSON.parse(raw)
    const updated=cached?.order
    if(!updated||Date.now()>cached.expiresAt){uni.removeStorageSync('lastOrderUpdate');return}
    const canSee=role.value==='ADMIN'||updated.requesterId===uid.value||updated.runnerId===uid.value
    if(!canSee)return
    const index=orders.value.findIndex(o=>o.id===updated.id)
    if(index>=0){
      const current=orders.value[index]
      if(current.status===updated.status){uni.removeStorageSync('lastOrderUpdate');return}
      orders.value=[...orders.value.slice(0,index),{...current,...updated},...orders.value.slice(index+1)]
    }else{
      orders.value=[updated,...orders.value]
    }
  }catch(e){uni.removeStorageSync('lastOrderUpdate')}
}

function canSeeOrder(order: ErrandOrder){
  return role.value==='ADMIN'||order.requesterId===uid.value||order.runnerId===uid.value
}

async function syncOrderDetails(){
  let cachedOrderId = 0
  try {
    const raw = uni.getStorageSync('lastOrderUpdate')
    const cached = raw ? JSON.parse(raw) : null
    cachedOrderId = Number(cached?.order?.id || 0)
  } catch (e) {}
  const targets=orders.value.filter(o=>canSeeOrder(o)&&(!['COMPLETED','CANCELED','DISPUTE_RESOLVED'].includes(o.status)||o.id===cachedOrderId)).slice(0,50)
  if(targets.length===0)return
  const details=await Promise.all(targets.map(async o=>{try{return await fetchOrderDetail(o.id)}catch(e){return null}}))
  const detailMap=new Map<number,ErrandOrder>()
  details.forEach(o=>{if(o)detailMap.set(o.id,o)})
  if(detailMap.size===0)return
  orders.value=orders.value.map(o=>detailMap.has(o.id)?{...o,...detailMap.get(o.id)!}:o)
}

async function load(){
  loading.value=true
  try{const r=await fetchOrders({page:1,size:100});orders.value=(r&&r.records)?r.records:(Array.isArray(r)?r:[]);mergeLastAcceptedOrder();mergeLastOrderUpdate();await syncOrderDetails();mergeLastOrderUpdate()}catch(e:any){mergeLastAcceptedOrder();mergeLastOrderUpdate();uni.showToast({title:e.message||'加载失败',icon:'none'})}
  finally{loading.value=false}
}
function onRefresh(){refreshing.value=true;load().finally(()=>refreshing.value=false)}
function onSearch(){load()}
function goDetail(id:number){uni.navigateTo({url:'/pages/order-detail/index?id='+id})}
function goHome(){uni.switchTab({url:'/pages/index/index'})}
function topAction(){uni.navigateTo({url:'/pages/stats/index'})}

onMounted(()=>{
  const c=uni.getStorageSync('currentUser')
  if(c){try{user.value=JSON.parse(c) as LoginUser;ctx.value={currentUserId:user.value.id||0}}catch(e){}}
  resetDefaultMode();load()
})

onShow(()=>{
  const c=uni.getStorageSync('currentUser')
  if(c){try{user.value=JSON.parse(c) as LoginUser;ctx.value={currentUserId:user.value.id||0}}catch(e){}}
  const preferred = uni.getStorageSync('myOrdersMode')
  if (preferred) {
    activeMode.value = preferred
    uni.removeStorageSync('myOrdersMode')
  } else if (!activeMode.value) {
    resetDefaultMode()
  }
  load()
})
</script>

<style lang="scss" scoped>
.orders-page{background:#F5F5F5;min-height:100vh;display:flex;flex-direction:column;overflow-x:hidden}
.top-bar{display:flex;justify-content:space-between;align-items:center;padding:16rpx 30rpx;background:#FFF}
.filter-drop{display:flex;align-items:center;gap:8rpx;font-size:30rpx;font-weight:600;color:#333}
.arrow{font-size:24rpx;color:#999}
.top-action{font-size:26rpx;color:#999}
.mode-tabs{display:flex;gap:14rpx;padding:0 24rpx 18rpx;background:#FFF}
.mode-tab{flex:1;text-align:center;padding:12rpx 0;border-radius:24rpx;background:#F5F5F5;color:#666;font-size:24rpx}
.mode-tab.active{background:#FFC300;color:#333;font-weight:700}
.filter-panel{position:absolute;top:90rpx;left:30rpx;background:#FFF;border-radius:16rpx;box-shadow:0 8rpx 30rpx rgba(0,0,0,.12);z-index:100;padding:10rpx 0;min-width:200rpx}
.f-opt{padding:16rpx 36rpx;font-size:26rpx;color:#333}
.f-opt.active{color:#FFC300;font-weight:600;background:#FFF8E1}
.search-bar{display:flex;align-items:center;margin:16rpx 24rpx;padding:12rpx 24rpx;background:#FFF;border-radius:36rpx;box-sizing:border-box}
.search-icon{font-size:28rpx;margin-right:12rpx}
.search-input{flex:1;font-size:26rpx;color:#333}
.order-list{flex:1;padding:0 24rpx;box-sizing:border-box;width:100%}
.empty-section{display:flex;flex-direction:column;align-items:center;padding-top:120rpx}
.empty-big{font-size:120rpx;margin-bottom:20rpx}
.empty-title{font-size:28rpx;color:#999;margin-bottom:6rpx}
.empty-sub{font-size:26rpx;color:#CCC;margin-bottom:30rpx}
.empty-btn{padding:16rpx 56rpx;background:linear-gradient(135deg,#FFC300,#FFB000);border-radius:40rpx;font-size:28rpx;font-weight:600;color:#333}
.order-card{background:#FFF;border-radius:20rpx;padding:24rpx;margin-bottom:18rpx;overflow:hidden;box-sizing:border-box}
.order-card.express-card{border:3rpx solid #FF2D55;box-shadow:0 10rpx 28rpx rgba(255,45,85,.14)}
.express-strip{margin:-24rpx -24rpx 18rpx;padding:14rpx 24rpx;border-radius:0;background:linear-gradient(135deg,#FF2D55,#FF7A00);color:#FFF;font-size:24rpx;font-weight:800}
.card-head{display:flex;justify-content:space-between;align-items:center;margin-bottom:10rpx;gap:12rpx}
.card-no{font-size:22rpx;color:#999;flex-shrink:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.card-title{font-size:30rpx;font-weight:600;color:#333;display:block;margin-bottom:10rpx;word-break:break-all}
.card-info{display:flex;flex-direction:column;gap:8rpx;margin-top:8rpx;min-width:0}
.addr-line{display:flex;align-items:flex-start;gap:10rpx;min-width:0;overflow:hidden}
.addr-dot{width:34rpx;height:34rpx;border-radius:17rpx;display:flex;align-items:center;justify-content:center;font-size:20rpx;font-weight:700;flex-shrink:0}
.addr-dot.pickup{background:#333;color:#FFF}.addr-dot.delivery{background:#FFC300;color:#333}
.addr-content{flex:1;min-width:0;width:0;font-size:24rpx;color:#666;line-height:34rpx;word-break:break-all;overflow-wrap:break-word}
.card-foot{display:flex;justify-content:space-between;align-items:center;margin-top:8rpx}
.fee{font-size:34rpx;font-weight:800;color:#FF9500}
.time{font-size:22rpx;color:#999}
.status-tag{padding:6rpx 14rpx;border-radius:8rpx;font-size:22rpx;color:#FFF}
.tag-group{display:flex;align-items:center;gap:8rpx;flex-shrink:0;flex-wrap:wrap;justify-content:flex-end}
.express-tag{padding:6rpx 12rpx;border-radius:8rpx;font-size:22rpx;background:#FF2D55;color:#FFF;font-weight:800}
.timeout-tag{padding:6rpx 12rpx;border-radius:8rpx;font-size:22rpx;background:#FFF1F0;color:#FF3B30;font-weight:700}
.s-warning{background:#FF9500}.s-primary{background:#FFC300;color:#333}.s-success{background:#34C759}.s-info{background:#999}.s-danger{background:#FF6B6B}
.loading-more{text-align:center;padding:30rpx;color:#999;font-size:24rpx}
.promo-bar{display:flex;align-items:center;justify-content:space-between;margin:20rpx 24rpx;padding:20rpx 28rpx;background:linear-gradient(135deg,#FFC300,#FFD54F);border-radius:20rpx}
.promo-texts{display:flex;flex-direction:column;gap:4rpx;flex:1;margin-left:12rpx}
.pt{font-size:26rpx;font-weight:700;color:#333}.ps{font-size:20rpx;color:#666}
.promo-btn{padding:12rpx 28rpx;background:#FFF;border-radius:32rpx;font-size:24rpx;font-weight:600;color:#333}
</style>
