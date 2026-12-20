<template>
  <view class="page">
    <view class="top-bar">
      <text class="title">{{ selectMode ? '选择常用地址' : '地址管理' }}</text>
      <view class="top-actions">
        <text class="add-btn" @tap="openAdd">+ 新增</text>
      </view>
    </view>

    <view v-if="list.length === 0" class="empty">
      <text class="empty-icon">📍</text>
      <text>暂无常用地址</text>
    </view>

    <view v-for="a in list" :key="a.id" class="addr-card" @tap="chooseAddress(a)">
      <view class="addr-head">
        <text class="addr-name">{{ a.name }}</text>
        <text v-if="a.isDefault === 1" class="default-tag">默认</text>
        <text v-if="hasPoint(a)" class="nav-tag">可导航</text>
        <text v-else class="warn-tag">需补选址</text>
      </view>
      <text class="addr-detail">{{ a.address }}</text>
      <text v-if="a.contactName" class="addr-contact">{{ a.contactName }} {{ a.contactPhone || '' }}</text>
      <view v-if="selectMode" class="select-tip">点击使用该地址</view>
      <view v-else class="addr-actions">
        <text @tap.stop="setDefault(a.id)">设为默认</text>
        <text @tap.stop="editAddr(a)">编辑</text>
        <text class="del" @tap.stop="delAddr(a.id)">删除</text>
      </view>
    </view>

    <view v-if="showAdd" class="modal" @tap="closeModal">
      <view class="modal-box" @tap.stop>
        <text class="modal-title">{{ editingId ? '编辑地址' : '新增地址' }}</text>
        <input v-model="form.name" placeholder="地址名称（如：宿舍、教学楼）" class="m-input" />

        <view class="map-pick" :class="{ selected: hasFormPoint }" @tap="chooseMapAddress">
          <view class="map-pick-main">
            <text class="map-pick-title">{{ form.address || '点击地图选择详细地址' }}</text>
            <text class="map-pick-sub">
              {{ hasFormPoint ? `坐标 ${formatCoord(form.latitude)}, ${formatCoord(form.longitude)}` : '必须通过地图选址，保存后才能用于导航' }}
            </text>
          </view>
          <text class="map-pick-btn">{{ hasFormPoint ? '重选' : '选址' }}</text>
        </view>

        <input v-model="form.contactName" placeholder="联系人" class="m-input" />
        <input v-model="form.contactPhone" placeholder="联系电话" class="m-input" />
        <view class="modal-btns">
          <text @tap="closeModal">取消</text>
          <text class="ok" @tap="saveAddr">保存</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref, onMounted } from 'vue'
import { fetchCommonAddresses, createCommonAddress, updateCommonAddress, deleteCommonAddress, setDefaultCommonAddress } from '../../api/index'
import type { CommonAddress } from '../../api/types'

const list = ref<CommonAddress[]>([])
const showAdd = ref(false)
const editingId = ref(0)
const selectMode = ref(false)
const selectTarget = ref('pickup')
const campusMapCenter = { latitude: 28.7465, longitude: 115.8602 }
const form = ref({
  name: '',
  address: '',
  latitude: 0,
  longitude: 0,
  contactName: '',
  contactPhone: '',
})

const hasFormPoint = computed(() => isValidPoint(form.value.latitude, form.value.longitude))

function isValidPoint(latitude?: number, longitude?: number) {
  const lat = Number(latitude)
  const lng = Number(longitude)
  return Number.isFinite(lat) && Number.isFinite(lng) && lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180 && lat !== 0 && lng !== 0
}

function hasPoint(a: CommonAddress) {
  return isValidPoint(a.latitude, a.longitude)
}

function formatCoord(value: number) {
  return Number(value || 0).toFixed(6)
}

async function load() {
  try {
    list.value = await fetchCommonAddresses()
  } catch (e: any) {
    uni.showToast({ title: e.message || '加载失败', icon: 'none' })
  }
}

function resetForm() {
  form.value = { name: '', address: '', latitude: 0, longitude: 0, contactName: '', contactPhone: '' }
}

function openAdd() {
  editingId.value = 0
  resetForm()
  showAdd.value = true
}

function closeModal() {
  showAdd.value = false
}

function chooseMapAddress() {
  uni.chooseLocation({
    latitude: campusMapCenter.latitude,
    longitude: campusMapCenter.longitude,
    success: (res: any) => {
      const latitude = Number(res.latitude || 0)
      const longitude = Number(res.longitude || 0)
      if (!isValidPoint(latitude, longitude)) {
        uni.showToast({ title: '地图未返回有效坐标，请重新选择', icon: 'none' })
        return
      }
      const parts = [res.name, res.address].filter(Boolean)
      form.value.address = parts.length ? parts.join(' ') : `${formatCoord(latitude)},${formatCoord(longitude)}`
      if (!form.value.name && res.name) form.value.name = res.name
      form.value.latitude = latitude
      form.value.longitude = longitude
    },
    fail: (err: any) => {
      if (String(err?.errMsg || '').includes('cancel')) return
      uni.showToast({ title: '地图选址失败，请检查定位和地图配置', icon: 'none' })
    },
  })
}

async function saveAddr() {
  if (!form.value.name.trim()) {
    uni.showToast({ title: '请填写地址名称', icon: 'none' })
    return
  }
  if (!form.value.address.trim() || !hasFormPoint.value) {
    uni.showToast({ title: '请先通过地图选择地址', icon: 'none' })
    return
  }
  try {
    const payload = { ...form.value }
    if (editingId.value) await updateCommonAddress(editingId.value, payload)
    else await createCommonAddress(payload)
    showAdd.value = false
    editingId.value = 0
    resetForm()
    uni.showToast({ title: '保存成功', icon: 'success' })
    load()
  } catch (e: any) {
    uni.showToast({ title: e.message || '保存失败', icon: 'none' })
  }
}

function editAddr(a: CommonAddress) {
  editingId.value = a.id
  form.value = {
    name: a.name,
    address: a.address,
    latitude: Number(a.latitude || 0),
    longitude: Number(a.longitude || 0),
    contactName: a.contactName || '',
    contactPhone: a.contactPhone || '',
  }
  showAdd.value = true
}

function chooseAddress(a: CommonAddress) {
  if (!selectMode.value) return
  if (!hasPoint(a)) {
    uni.showToast({ title: '该地址缺少地图坐标，请先编辑选址', icon: 'none' })
    return
  }
  uni.setStorageSync('selectedAddress', JSON.stringify({
    target: selectTarget.value,
    address: a.address,
    name: a.name,
    latitude: Number(a.latitude),
    longitude: Number(a.longitude),
    ts: Date.now(),
  }))
  uni.navigateBack()
}

async function delAddr(id: number) {
  uni.showModal({
    title: '删除地址',
    content: '确定删除这个常用地址吗？',
    success: async (res) => {
      if (!res.confirm) return
      try {
        await deleteCommonAddress(id)
        load()
      } catch (e: any) {
        uni.showToast({ title: e.message || '删除失败', icon: 'none' })
      }
    },
  })
}

async function setDefault(id: number) {
  try {
    await setDefaultCommonAddress(id)
    load()
  } catch (e: any) {
    uni.showToast({ title: e.message || '设置失败', icon: 'none' })
  }
}

onMounted(() => {
  const pages = getCurrentPages()
  const page = pages[pages.length - 1] as any
  const opts = page.options || {}
  selectMode.value = opts.mode === 'select'
  selectTarget.value = opts.target || 'pickup'
  load()
})
</script>

<style scoped>
.page{background:#F5F5F5;min-height:100vh}
.top-bar{display:flex;justify-content:space-between;align-items:center;padding:20rpx 30rpx;background:#FFF}
.top-actions{display:flex;gap:20rpx;align-items:center}
.title{font-size:32rpx;font-weight:700}
.add-btn{color:#FFC300;font-size:28rpx;font-weight:600}
.empty{text-align:center;padding:200rpx 0;color:#999;display:flex;flex-direction:column;align-items:center;gap:12rpx}
.empty-icon{font-size:80rpx}
.addr-card{margin:16rpx 24rpx;background:#FFF;border-radius:16rpx;padding:24rpx}
.addr-head{display:flex;align-items:center;gap:12rpx;margin-bottom:10rpx;flex-wrap:wrap}
.addr-name{font-size:30rpx;font-weight:600;max-width:360rpx;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.default-tag,.nav-tag,.warn-tag{font-size:20rpx;padding:2rpx 12rpx;border-radius:8rpx}
.default-tag{color:#FFC300;background:#FFF8E1}
.nav-tag{color:#159947;background:#E9F8EF}
.warn-tag{color:#E68A00;background:#FFF3D9}
.addr-detail{display:block;font-size:26rpx;color:#666;margin-bottom:6rpx;line-height:1.5}
.addr-contact{display:block;font-size:24rpx;color:#999}
.addr-actions{display:flex;gap:30rpx;margin-top:16rpx;font-size:24rpx;color:#FFC300}
.addr-actions .del{color:#FF6B6B}
.select-tip{margin-top:16rpx;color:#FFC300;font-size:24rpx;font-weight:600}
.modal{position:fixed;top:0;left:0;right:0;bottom:0;background:rgba(0,0,0,.4);display:flex;align-items:center;justify-content:center;z-index:200;padding:24rpx;box-sizing:border-box}
.modal-box{width:640rpx;max-width:100%;background:#FFF;border-radius:20rpx;padding:36rpx;box-sizing:border-box}
.modal-title{font-size:30rpx;font-weight:700;text-align:center;display:block;margin-bottom:24rpx}
.m-input{width:100%;height:72rpx;background:#F8F8F8;border-radius:12rpx;padding:0 20rpx;margin-bottom:16rpx;font-size:26rpx;box-sizing:border-box}
.map-pick{display:flex;align-items:center;justify-content:space-between;gap:16rpx;background:#F8F8F8;border:2rpx solid transparent;border-radius:14rpx;padding:20rpx;margin-bottom:16rpx}
.map-pick.selected{background:#FFFDF2;border-color:#FFE082}
.map-pick-main{flex:1;min-width:0}
.map-pick-title{display:block;font-size:26rpx;color:#333;line-height:1.45;word-break:break-all}
.map-pick-sub{display:block;margin-top:8rpx;font-size:22rpx;color:#999;line-height:1.35}
.map-pick-btn{flex-shrink:0;background:#FFC300;color:#333;border-radius:999rpx;padding:12rpx 22rpx;font-size:24rpx;font-weight:700}
.modal-btns{display:flex;justify-content:flex-end;gap:30rpx;margin-top:20rpx;font-size:28rpx}
.modal-btns .ok{color:#FFC300;font-weight:700}
</style>
