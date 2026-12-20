<template>
  <view class="page">
    <view class="top-bar">
      <text class="title">{{ selectMode ? '选择地址' : '地址管理' }}</text>
      <view class="top-actions">
        <text class="add-btn" @tap="openAdd">+ 新增</text>
      </view>
    </view>

    <view v-if="list.length===0" class="empty">
      <text class="empty-icon">📍</text>
      <text>暂无常用地址</text>
    </view>

    <view v-for="a in list" :key="a.id" class="addr-card" @tap="chooseAddress(a)">
      <view class="addr-head">
        <text class="addr-name">{{ a.name }}</text>
        <text v-if="a.isDefault===1" class="default-tag">默认</text>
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

    <view v-if="showAdd" class="modal" @tap="showAdd=false">
      <view class="modal-box" @tap.stop>
        <text class="modal-title">{{ editingId ? '编辑' : '新增' }}地址</text>
        <input v-model="form.name" placeholder="地址名称（如：宿舍、教学楼）" class="m-input" />
        <input v-model="form.address" placeholder="详细地址" class="m-input" />
        <input v-model="form.contactName" placeholder="联系人" class="m-input" />
        <input v-model="form.contactPhone" placeholder="联系电话" class="m-input" />
        <view class="modal-btns">
          <text @tap="showAdd=false">取消</text>
          <text class="ok" @tap="saveAddr">保存</text>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { fetchCommonAddresses, createCommonAddress, updateCommonAddress, deleteCommonAddress, setDefaultCommonAddress } from '../../api/index'
import type { CommonAddress } from '../../api/types'

const list = ref<CommonAddress[]>([])
const showAdd = ref(false)
const editingId = ref(0)
const selectMode = ref(false)
const selectTarget = ref('pickup')
const form = ref({ name: '', address: '', contactName: '', contactPhone: '' })

async function load() {
  try { list.value = await fetchCommonAddresses() }
  catch (e: any) { uni.showToast({ title: e.message || '加载失败', icon: 'none' }) }
}

function openAdd() {
  editingId.value = 0
  form.value = { name: '', address: '', contactName: '', contactPhone: '' }
  showAdd.value = true
}

async function saveAddr() {
  if (!form.value.name || !form.value.address) { uni.showToast({ title: '请填写名称和地址', icon: 'none' }); return }
  try {
    if (editingId.value) await updateCommonAddress(editingId.value, { ...form.value })
    else await createCommonAddress({ ...form.value })
    showAdd.value = false
    editingId.value = 0
    form.value = { name: '', address: '', contactName: '', contactPhone: '' }
    uni.showToast({ title: '保存成功', icon: 'success' })
    load()
  } catch (e: any) {
    uni.showToast({ title: e.message || '保存失败', icon: 'error' })
  }
}

function editAddr(a: CommonAddress) {
  editingId.value = a.id
  form.value = { name: a.name, address: a.address, contactName: a.contactName || '', contactPhone: a.contactPhone || '' }
  showAdd.value = true
}

function chooseAddress(a: CommonAddress) {
  if (!selectMode.value) return
  uni.setStorageSync('selectedAddress', JSON.stringify({ target: selectTarget.value, address: a.address, name: a.name, ts: Date.now() }))
  uni.navigateBack()
}

async function delAddr(id: number) {
  uni.showModal({
    title: '删除地址',
    content: '确定删除？',
    success: async (res) => {
      if (!res.confirm) return
      try { await deleteCommonAddress(id); load() }
      catch (e: any) { uni.showToast({ title: e.message || '删除失败', icon: 'error' }) }
    },
  })
}

async function setDefault(id: number) {
  try { await setDefaultCommonAddress(id); load() }
  catch (e: any) { uni.showToast({ title: '设置失败', icon: 'none' }) }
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
.addr-head{display:flex;align-items:center;gap:12rpx;margin-bottom:10rpx}
.addr-name{font-size:30rpx;font-weight:600}
.default-tag{font-size:20rpx;color:#FFC300;background:#FFF8E1;padding:2rpx 12rpx;border-radius:8rpx}
.addr-detail{display:block;font-size:26rpx;color:#666;margin-bottom:6rpx}
.addr-contact{display:block;font-size:24rpx;color:#999}
.addr-actions{display:flex;gap:30rpx;margin-top:16rpx;font-size:24rpx;color:#FFC300}
.addr-actions .del{color:#FF6B6B}
.select-tip{margin-top:16rpx;color:#FFC300;font-size:24rpx;font-weight:600}
.modal{position:fixed;top:0;left:0;right:0;bottom:0;background:rgba(0,0,0,.4);display:flex;align-items:center;justify-content:center;z-index:200}
.modal-box{width:600rpx;background:#FFF;border-radius:20rpx;padding:36rpx}
.modal-title{font-size:30rpx;font-weight:700;text-align:center;display:block;margin-bottom:24rpx}
.m-input{width:100%;height:72rpx;background:#F8F8F8;border-radius:12rpx;padding:0 20rpx;margin-bottom:16rpx;font-size:26rpx;box-sizing:border-box}
.modal-btns{display:flex;justify-content:flex-end;gap:30rpx;margin-top:20rpx;font-size:28rpx}
.modal-btns .ok{color:#FFC300;font-weight:700}
</style>
