<template>
  <view class="publish-page">
    <view class="mode-header" style="background:linear-gradient(135deg,#FF2D55,#FF3B30)">
      <text class="mode-icon">⚡</text>
      <view class="mode-info">
        <text class="mode-title" style="color:#FFF">1对1急送</text>
        <text class="mode-desc" style="color:rgba(255,255,255,.85)">专属优先配送 · 最快送达</text>
      </view>
    </view>

    <view class="section">
      <text class="section-title">取送地址</text>
      <view class="addr-card" @tap="openPicker('pickup')">
        <view class="addr-dot pickup">取</view>
        <view class="addr-content">
          <text class="addr-label">取件地址 <text class="required">*</text></text>
          <text class="addr-text" :class="{placeholder:!form.pickupAddress}">{{ form.pickupAddress || '点击选择取件地址' }}</text>
        </view>
        <text class="addr-arrow">›</text>
      </view>
      <view class="addr-card" @tap="openPicker('delivery')">
        <view class="addr-dot delivery">收</view>
        <view class="addr-content">
          <text class="addr-label">收件地址 <text class="required">*</text></text>
          <text class="addr-text" :class="{placeholder:!form.deliveryAddress}">{{ form.deliveryAddress || '点击选择收件地址' }}</text>
        </view>
        <text class="addr-arrow">›</text>
      </view>
    </view>

    <view class="section">
      <text class="section-title">物品信息</text>
      <view class="type-chip fixed">
        <text class="type-icon">急</text>
        <view class="type-info">
          <text class="type-name">1对1急送</text>
          <text class="type-desc">专属跑腿员接单后需专心送达</text>
        </view>
      </view>
      <view class="form-item">
        <text class="label">标题 <text class="required">*</text></text>
        <input v-model="form.title" class="input" placeholder="例如：急送重要文件" />
      </view>
      <view class="form-item">
        <text class="label">物品描述</text>
        <input v-model="form.itemDesc" class="input" placeholder="描述物品类型和数量" />
      </view>
    </view>

    <view class="section">
      <text class="section-title">系统定价</text>
      <view class="fee-notice"><text>系统自动计算急送费用，不支持手动加价</text></view>
      <view class="form-item">
        <text class="label">本次费用</text>
        <view class="system-fee">
          <text class="unit-left">¥</text>
          <text class="fee-value">{{ form.fee || 0 }}</text>
        </view>
      </view>
    </view>

    <view class="section">
      <text class="section-title">备注</text>
      <textarea v-model="form.remark" class="textarea" placeholder="其他补充说明（选填）" />
    </view>

    <view class="section">
      <text class="section-title">订单凭证图片</text>
      <view v-if="proofImagePath" class="proof-box">
        <image class="proof-preview" :src="proofImagePath" mode="aspectFill" @tap="previewProof" />
        <text class="proof-remove" @tap="removeProof">删除</text>
      </view>
      <view v-else class="proof-upload" @tap="chooseProof">上传物品照片或交接凭证</view>
    </view>

    <button class="submit-btn" :loading="submitting" @tap="handleSubmit">确认下单 ¥{{ form.fee || 0 }}</button>
    <view class="safe-bottom"></view>

    <view v-if="pickerShow" class="modal-mask" @tap="pickerShow=false">
      <view class="addr-modal" @tap.stop>
        <text class="am-title">选择{{ pickerTarget==='pickup'?'取件':'收件' }}地址</text>
        <view class="am-option" @tap="doMapPick"><text class="am-opt-icon">🗺️</text><view class="am-opt-info"><text class="am-opt-label">地图选址</text><text class="am-opt-desc">微信地图选择位置</text></view><text class="am-opt-arrow">›</text></view>
        <view class="am-cancel" @tap="pickerShow=false">取消</view>
      </view>
    </view>
  </view>
</template>
<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { createOrder, fetchBicyclingRoute, fetchRewardSuggestion, uploadOrderAttachment } from '../../api/index'
import type { LoginUser } from '../../api/types'
import { calculateRouteRewardEstimate, estimateRouteDurationMinutes } from '../../utils/routeRewardEstimate'
const DEFAULT_ESTIMATED_MINUTES=30
type Point = { latitude: number; longitude: number }
const user=ref<LoginUser|null>(null)
const submitting=ref(false)
const pickerShow=ref(false);const pickerTarget=ref('pickup');const manualAddr=ref('')
const form=reactive({pickupAddress:'',deliveryAddress:'',title:'',itemDesc:'',fee:0,remark:'',estimatedMinutes:DEFAULT_ESTIMATED_MINUTES})
const selectedPoints=reactive<{pickup?:Point;delivery?:Point}>({})
const estimatedDistance=ref(0)
const estimatedRouteMinutes=ref(0)
const proofImagePath=ref('')
function openPicker(t:string){pickerTarget.value=t;manualAddr.value='';pickerShow.value=true}

function doMapPick() {
  uni.chooseLocation({
    success: (res) => {
      const address = [res.name, res.address].filter(Boolean).join(' ').trim()
      if (!address) {
        uni.showToast({ title: '未获取到地址', icon: 'none' })
        return
      }
      const point = { latitude: Number(res.latitude || 0), longitude: Number(res.longitude || 0) }
      if (pickerTarget.value === 'pickup') { form.pickupAddress = address; selectedPoints.pickup = point }
      else { form.deliveryAddress = address; selectedPoints.delivery = point }
      pickerShow.value = false
      updateLocalEstimate()
      uni.showToast({ title: '选址成功', icon: 'success' })
    },
    fail: (err: any) => {
      if (String(err?.errMsg || '').includes('cancel')) return
      uni.showToast({ title: '地图选址失败，请检查定位权限', icon: 'none' })
    },
  })
}
function chooseProof(){uni.chooseImage({count:1,sizeType:['compressed'],success:(res)=>{proofImagePath.value=res.tempFilePaths[0]}})}
function removeProof(){proofImagePath.value=''}
function previewProof(){if(proofImagePath.value)uni.previewImage({urls:[proofImagePath.value],current:proofImagePath.value})}
function estimateDistance(){
  if(!selectedPoints.pickup||!selectedPoints.delivery)return 0
  const lat=111000*(selectedPoints.pickup.latitude-selectedPoints.delivery.latitude)
  const lng=111000*(selectedPoints.pickup.longitude-selectedPoints.delivery.longitude)*Math.cos((selectedPoints.pickup.latitude+selectedPoints.delivery.latitude)*Math.PI/360)
  return Math.sqrt(lat*lat+lng*lng)
}
async function updateLocalEstimate(){
  if(!selectedPoints.pickup||!selectedPoints.delivery){
    estimatedDistance.value=0
    estimatedRouteMinutes.value=0
    form.estimatedMinutes=DEFAULT_ESTIMATED_MINUTES
    return
  }
  const route=await resolveRouteEstimate(selectedPoints.pickup,selectedPoints.delivery)
  estimatedDistance.value=route.distanceMeters
  estimatedRouteMinutes.value=route.durationMinutes
  const estimate=calculateRouteRewardEstimate({taskType:'EXPRESS',routeDistanceMeters:estimatedDistance.value,routeDurationMinutes:estimatedRouteMinutes.value,isUrgent:1})
  form.estimatedMinutes=estimate.estimatedMinutes
  form.fee=estimate.suggestedReward
}
async function resolveRouteEstimate(pickup:Point,delivery:Point){
  try{
    const route=await fetchBicyclingRoute({originLat:pickup.latitude,originLng:pickup.longitude,destinationLat:delivery.latitude,destinationLng:delivery.longitude})
    const distanceMeters=Number(route?.distanceMeters||0)
    if(distanceMeters>0)return{distanceMeters,durationMinutes:Math.ceil(Number(route?.durationSeconds||0)/60)||estimateRouteDurationMinutes(distanceMeters)}
  }catch(e){}
  const distanceMeters=estimateDistance()
  return{distanceMeters,durationMinutes:estimateRouteDurationMinutes(distanceMeters)}
}
async function applyRewardSuggestion(){
  await updateLocalEstimate()
  try{
    const suggestion=await fetchRewardSuggestion({taskType:'EXPRESS',estimatedMinutes:form.estimatedMinutes,isUrgent:1,distanceMeters:estimatedDistance.value||undefined})
    if(suggestion?.suggestedReward){
      const estimate=calculateRouteRewardEstimate({taskType:'EXPRESS',routeDistanceMeters:estimatedDistance.value,routeDurationMinutes:estimatedRouteMinutes.value,backendSuggestedReward:suggestion.suggestedReward,backendBaseReward:suggestion.baseReward,isUrgent:1})
      form.estimatedMinutes=estimate.estimatedMinutes
      form.fee=estimate.suggestedReward
    }
  }catch(e){}
}
async function handleSubmit(){
  if(!form.pickupAddress){uni.showToast({title:'请选择取件地址',icon:'none'});return}
  if(!form.deliveryAddress){uni.showToast({title:'请选择收件地址',icon:'none'});return}
  if(!form.title.trim()){uni.showToast({title:'请输入标题',icon:'none'});return}
  if(!user.value){uni.showToast({title:'请先登录',icon:'none'});return}
  if(submitting.value)return;submitting.value=true
  try{await applyRewardSuggestion();const created=await createOrder({requesterId:user.value.id,type:'EXPRESS',title:form.title.trim(),pickupAddress:form.pickupAddress,pickupLatitude:selectedPoints.pickup?.latitude,pickupLongitude:selectedPoints.pickup?.longitude,deliveryAddress:form.deliveryAddress,deliveryLatitude:selectedPoints.delivery?.latitude,deliveryLongitude:selectedPoints.delivery?.longitude,itemDesc:form.itemDesc||'急送物品',fee:form.fee,remark:form.remark,estimatedMinutes: form.estimatedMinutes,isUrgent:1});if(proofImagePath.value)await uploadOrderAttachment(created.id,'PUBLISH_PROOF',proofImagePath.value);uni.showToast({title:'下单成功',icon:'success'});setTimeout(()=>uni.switchTab({url:'/pages/my-orders/index'}),1200)}catch(e:any){uni.showToast({title:e.message||'下单失败',icon:'error'})}finally{submitting.value=false}
}
onMounted(()=>{try{const c=uni.getStorageSync('currentUser');if(c)user.value=JSON.parse(c);const p=getCurrentPages();const pg=p[p.length-1] as any;const opts=pg.options||{};if(opts.pickup)form.pickupAddress=decodeURIComponent(opts.pickup);if(opts.to||opts.delivery)form.deliveryAddress=decodeURIComponent(opts.to||opts.delivery);if(opts.pickupLat&&opts.pickupLng)selectedPoints.pickup={latitude:Number(opts.pickupLat),longitude:Number(opts.pickupLng)};if(opts.deliveryLat&&opts.deliveryLng)selectedPoints.delivery={latitude:Number(opts.deliveryLat),longitude:Number(opts.deliveryLng)};if(opts.title)form.title=decodeURIComponent(opts.title);if(opts.desc)form.itemDesc=decodeURIComponent(opts.desc);if(opts.remark)form.remark=decodeURIComponent(opts.remark);updateLocalEstimate()}catch(e){}})
</script>
<style scoped>
.publish-page{background:#F5F5F5;min-height:100vh;padding-bottom:40rpx}
.mode-header{display:flex;align-items:center;padding:30rpx;gap:20rpx}
.mode-icon{font-size:56rpx}
.mode-title{font-size:36rpx;font-weight:800;display:block}
.mode-desc{font-size:24rpx;display:block;margin-top:4rpx}
.section{margin:20rpx 24rpx;background:#FFF;border-radius:20rpx;padding:24rpx}
.section-title{font-size:28rpx;font-weight:700;color:#333;display:block;margin-bottom:16rpx}
.required{color:#FF6B6B}
.type-chip{display:flex;align-items:center;gap:14rpx;padding:20rpx 18rpx;border-radius:16rpx;background:#FFF0F0;border:2rpx solid #FF2D55;margin-bottom:18rpx}
.type-icon{width:46rpx;height:46rpx;border-radius:23rpx;background:#FF2D55;color:#FFF;font-size:22rpx;font-weight:900;display:flex;align-items:center;justify-content:center;flex-shrink:0}
.type-info{display:flex;flex-direction:column;gap:4rpx;min-width:0}
.type-name{font-size:26rpx;color:#333;font-weight:800}
.type-desc{font-size:22rpx;color:#FF2D55;line-height:32rpx}
.addr-card{display:flex;align-items:center;padding:20rpx 0;border-bottom:1rpx solid #F0F0F0;gap:16rpx}
.addr-card:last-child{border-bottom:none}
.addr-dot{width:44rpx;height:44rpx;border-radius:22rpx;display:flex;align-items:center;justify-content:center;font-size:24rpx;font-weight:700;color:#FFF;flex-shrink:0}
.addr-dot.pickup{background:#333}
.addr-dot.delivery{background:#FF2D55}
.addr-content{flex:1}
.addr-label{font-size:24rpx;color:#999;display:block;margin-bottom:4rpx}
.addr-text{font-size:28rpx;color:#333}
.addr-text.placeholder{color:#CCC;font-size:26rpx}
.addr-arrow{font-size:36rpx;color:#CCC}
.form-item{display:flex;align-items:center;padding:18rpx 0;border-bottom:1rpx solid #F0F0F0}
.form-item:last-child{border-bottom:none}
.label{font-size:26rpx;color:#666;width:140rpx;flex-shrink:0}
.input{flex:1;font-size:26rpx;color:#333;text-align:right}
.fee-notice{padding:12rpx 16rpx;background:#FFF0F0;border-radius:10rpx;margin-bottom:12rpx;font-size:22rpx;color:#FF2D55}
.min-fee{font-weight:700}
.system-fee{flex:1;display:flex;align-items:center;justify-content:flex-end;gap:4rpx}
.unit-left{font-size:30rpx;font-weight:700;color:#FF2D55}
.fee-value{font-size:36rpx;font-weight:700;color:#333;text-align:right}
.textarea{width:100%;height:150rpx;background:#F8F8F8;border-radius:12rpx;padding:16rpx;font-size:26rpx;box-sizing:border-box}
.proof-upload{height:120rpx;border:2rpx dashed #DDD;border-radius:16rpx;display:flex;align-items:center;justify-content:center;color:#999;font-size:26rpx;background:#FAFAFA}.proof-box{display:flex;align-items:center;gap:20rpx}.proof-preview{width:160rpx;height:160rpx;border-radius:14rpx;background:#F5F5F5}.proof-remove{font-size:26rpx;color:#FF6B6B}
.submit-btn{width:calc(100% - 48rpx);margin:30rpx 24rpx;height:88rpx;line-height:88rpx;background:linear-gradient(135deg,#FF2D55,#FF3B30);border-radius:44rpx;font-size:32rpx;font-weight:700;color:#FFF;border:none;text-align:center}
.safe-bottom{height:60rpx}
.modal-mask{position:fixed;top:0;left:0;right:0;bottom:0;background:rgba(0,0,0,.45);display:flex;align-items:flex-end;justify-content:center;z-index:200}
.addr-modal{width:100%;background:#FFF;border-radius:32rpx 32rpx 0 0;padding:30rpx;max-height:85vh;display:flex;flex-direction:column}
.am-title{font-size:32rpx;font-weight:700;color:#333;display:block;margin-bottom:20rpx;text-align:center}
.am-option{display:flex;align-items:center;padding:22rpx 0;border-bottom:1rpx solid #F0F0F0;gap:12rpx}
.am-opt-icon{font-size:40rpx;flex-shrink:0}
.am-opt-info{flex:1;display:flex;flex-direction:column;gap:4rpx}
.am-opt-label{font-size:30rpx;color:#333;font-weight:600}
.am-opt-desc{font-size:24rpx;color:#999}
.am-opt-arrow{font-size:32rpx;color:#CCC;flex-shrink:0}
.am-section-label{font-size:24rpx;color:#999;margin:16rpx 0 10rpx}
.loc-list{max-height:320rpx}
.loc-item{display:flex;align-items:center;justify-content:space-between;padding:22rpx 16rpx;border-radius:14rpx;margin-bottom:8rpx;background:#F8F8F8}
.loc-left{display:flex;align-items:center;gap:14rpx;flex:1}
.loc-icon{font-size:32rpx}
.loc-info{display:flex;flex-direction:column;gap:4rpx}
.loc-name{font-size:28rpx;color:#333;font-weight:500}
.loc-detail{font-size:22rpx;color:#999}
.loc-check{font-size:28rpx;color:#34C759;font-weight:700}
.manual-row{display:flex;align-items:center;gap:16rpx;margin:8rpx 0 16rpx}
.mp-input-inline{flex:1;height:72rpx;background:#F8F8F8;border-radius:14rpx;padding:0 20rpx;font-size:26rpx}
.mp-ok-inline{padding:14rpx 32rpx;background:#FF2D55;color:#FFF;border-radius:14rpx;font-size:26rpx;font-weight:700;flex-shrink:0}
.am-cancel{text-align:center;padding:24rpx 0 10rpx;font-size:28rpx;color:#999}
</style>
