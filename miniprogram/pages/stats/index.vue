<template>
  <view class="page">
    <view class="top-bar"><text class="title">数据统计</text></view>

    <!-- 核心指标 -->
    <view class="kpi-row">
      <view class="kpi"><text class="kpi-val">{{dash.userCount||0}}</text><text class="kpi-lbl">用户</text></view>
      <view class="kpi"><text class="kpi-val">{{dash.orderCount||0}}</text><text class="kpi-lbl">订单</text></view>
      <view class="kpi"><text class="kpi-val" style="color:#FF9500">{{dash.pendingOrderCount||0}}</text><text class="kpi-lbl">待接单</text></view>
      <view class="kpi"><text class="kpi-val" style="color:#34C759">{{dash.completedOrderCount||0}}</text><text class="kpi-lbl">已完成</text></view>
    </view>
    <view class="kpi-row">
      <view class="kpi"><text class="kpi-val" style="color:#FF6B6B">{{dash.disputeCount||0}}</text><text class="kpi-lbl">投诉中</text></view>
      <view class="kpi"><text class="kpi-val">{{dash.timeoutOrderCount||0}}</text><text class="kpi-lbl">超时单</text></view>
      <view class="kpi"><text class="kpi-val">--</text><text class="kpi-lbl">今日新增</text></view>
      <view class="kpi"><text class="kpi-val">--</text><text class="kpi-lbl">活跃跑腿</text></view>
    </view>

    <!-- 订单趋势图 (Canvas) -->
    <view class="chart-card">
      <text class="chart-title">近7天订单趋势</text>
      <canvas type="2d" id="trendCanvas" class="chart-canvas"></canvas>
      <view v-if="trendData.length===0" class="chart-empty"><text>暂无数据</text></view>
    </view>

    <!-- 任务类型分布 -->
    <view class="chart-card">
      <text class="chart-title">任务类型分布</text>
      <view v-if="typeData.length===0" class="chart-empty"><text>暂无数据</text></view>
      <view v-for="t in typeData" :key="t.name" class="bar-item">
        <text class="bar-label">{{typeLabel(t.name)}}</text>
        <view class="bar-track"><view class="bar-fill" :style="{width:barWidth(t.value)+'%',background:barColor(typeLabel(t.name))}"></view></view>
        <text class="bar-val">{{t.value}}</text>
      </view>
    </view>

    <!-- 订单状态分布 -->
    <view class="chart-card">
      <text class="chart-title">订单状态分布</text>
      <view v-if="statusData.length===0" class="chart-empty"><text>暂无数据</text></view>
      <view v-for="s in statusData" :key="s.name" class="bar-item">
        <text class="bar-label">{{statusLabel(s.name)}}</text>
        <view class="bar-track"><view class="bar-fill" :style="{width:barWidth(s.value)+'%',background:statusColor(statusLabel(s.name))}"></view></view>
        <text class="bar-val">{{s.value}}</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { fetchDashboard, fetchOrderTrend, fetchTaskTypeStats, fetchOrderStatusStats } from '../../api/index'
import type { Dashboard, DateCountPoint, NameValuePoint } from '../../api/types'

const dash = ref<Partial<Dashboard>>({})
const trendData = ref<DateCountPoint[]>([])
const typeData = ref<NameValuePoint[]>([])
const statusData = ref<NameValuePoint[]>([])

function barWidth(v:number):number {
  const max = Math.max(...[...typeData.value,...statusData.value].map(d=>d.value),1)
  return Math.max(8,(v/max)*100)
}

function typeLabel(name:string):string {
  const map:Record<string,string>={
    SEND:'帮我跑腿',
    EXPRESS:'急送',
    HELP:'帮忙',
    FOOD:'食堂带饭',
    FETCH:'代取快递',
    DOCUMENT:'文件代送',
    QUEUE:'排队代办',
    OTHER:'其他任务',
  }
  return map[String(name||'').toUpperCase()] || name || '其他'
}

function statusLabel(name:string):string {
  const map:Record<string,string>={
    PENDING:'待接单',
    ACCEPTED:'已接单',
    PICKED_UP:'已取件',
    DELIVERED:'已送达',
    COMPLETED:'已完成',
    CANCELED:'已取消',
    DISPUTED:'投诉中',
    DISPUTE_RESOLVED:'投诉已处理',
  }
  return map[String(name||'').toUpperCase()] || name || '未知'
}

function barColor(name:string):string {
  const colors:Record<string,string>={快递代取:'#FFC300',食堂代买:'#FF9500',代买采购:'#FF6B6B',帮个忙:'#34C759',快递:'#FFC300',食堂:'#FF9500',代买:'#FF6B6B',帮忙:'#34C759'}
  return colors[name]||'#4A90D9'
}

function statusColor(name:string):string {
  const colors:Record<string,string>={待接单:'#FF9500',已接单:'#FFC300',已取件:'#4A90D9',已送达:'#34C759',已完成:'#34C759',已取消:'#999',投诉中:'#FF6B6B',投诉已处理:'#34C759'}
  return colors[name]||'#999'
}

async function load(){
  try{dash.value=await fetchDashboard()}catch(e){}
  try{trendData.value=await fetchOrderTrend(7)}catch(e){}
  try{typeData.value=await fetchTaskTypeStats()}catch(e){}
  try{statusData.value=await fetchOrderStatusStats()}catch(e){}
  setTimeout(()=>drawTrend(),500)
}

function drawTrend(){
  const query = uni.createSelectorQuery()
  query.select('#trendCanvas').fields({node:true,size:true}).exec((res:any)=>{
    if(!res[0]||!res[0].node)return
    const canvas = res[0].node
    const ctx = canvas.getContext('2d')
    const dpr = uni.getWindowInfo().pixelRatio
    canvas.width = res[0].width * dpr
    canvas.height = res[0].height * dpr
    ctx.scale(dpr, dpr)
    const w = res[0].width
    const h = res[0].height
    const pad = {top:20,right:20,bottom:30,left:40}
    const cw = w-pad.left-pad.right
    const ch = h-pad.top-pad.bottom
    if(trendData.value.length===0)return

    const maxVal = Math.max(...trendData.value.map(d=>d.count),1)
    ctx.clearRect(0,0,w,h)
    // Axes
    ctx.strokeStyle='#E0E0E0'
    ctx.lineWidth=1
    for(let i=0;i<=4;i++){
      const y = pad.top + (ch/4)*i
      ctx.beginPath();ctx.moveTo(pad.left,y);ctx.lineTo(w-pad.right,y);ctx.stroke()
      ctx.fillStyle='#999';ctx.font='10px sans-serif';ctx.textAlign='right'
      ctx.fillText(String(Math.round(maxVal*(1-i/4))),pad.left-6,y+4)
    }
    // Bars
    const barW = Math.min(28,cw/trendData.value.length-8)
    trendData.value.forEach((d,i)=>{
      const x = pad.left + (cw/trendData.value.length)*i + (cw/trendData.value.length-barW)/2
      const barH = (d.count/maxVal)*ch
      const y = pad.top+ch-barH
      ctx.fillStyle='#FFC300'
      ctx.fillRect(x,y,barW,barH)
      ctx.fillStyle='#999';ctx.textAlign='center';ctx.font='9px sans-serif'
      ctx.fillText(d.date.slice(5),x+barW/2,pad.top+ch+18)
    })
  })
}

onMounted(()=>load())
</script>

<style scoped>
.page{background:#F5F5F5;min-height:100vh;padding-bottom:80rpx}
.top-bar{padding:20rpx 30rpx;background:#FFF}.title{font-size:32rpx;font-weight:700}

.kpi-row{display:grid;grid-template-columns:repeat(4,1fr);gap:8rpx;margin:12rpx 20rpx}
.kpi{background:#FFF;border-radius:14rpx;padding:18rpx 6rpx;text-align:center}
.kpi-val{display:block;font-size:30rpx;font-weight:800;color:#333}
.kpi-lbl{display:block;font-size:20rpx;color:#999;margin-top:4rpx}

.chart-card{margin:12rpx 20rpx;background:#FFF;border-radius:16rpx;padding:24rpx}
.chart-title{font-size:28rpx;font-weight:700;color:#333;display:block;margin-bottom:16rpx}
.chart-canvas{width:100%;height:300rpx}
.chart-empty{text-align:center;padding:60rpx 0;color:#999;font-size:24rpx}

.bar-item{display:flex;align-items:center;margin-bottom:14rpx;gap:12rpx}
.bar-label{width:100rpx;font-size:22rpx;color:#666;text-align:right;flex-shrink:0}
.bar-track{flex:1;height:22rpx;background:#F0F0F0;border-radius:11rpx;overflow:hidden}
.bar-fill{height:100%;border-radius:11rpx;min-width:8rpx;transition:width .4s}
.bar-val{width:60rpx;font-size:22rpx;color:#333;font-weight:600}
</style>
