<template>
  <view class="page">
    <view class="top-bar"><text class="title">用户管理</text></view>
    <view class="search-bar"><text>🔍</text><input v-model="kw" placeholder="搜索用户名/昵称/学号" class="s-input" @confirm="load"/></view>
    <view v-for="u in filteredList" :key="u.id" class="user-card" @tap="openDetail(u)">
      <view class="u-left">
        <text class="u-name">{{displayName(u)}}</text>
        <view class="u-tags">
          <text class="u-role" :class="'r-'+u.role">{{roleLabel(u.role)}}</text>
          <text class="u-status" :class="u.status==='ACTIVE'?'st-active':'st-disabled'">{{u.status==='ACTIVE'?'正常':'禁用'}}</text>
        </view>
        <text class="u-phone">{{u.phone||'未填手机号'}}</text>
      </view>
      <view class="u-right">
        <text class="u-action" :class="u.status==='ACTIVE'?'danger':'primary'" @tap.stop="toggleStatus(u)">{{u.status==='ACTIVE'?'禁用':'恢复'}}</text>
        <text class="u-arrow">›</text>
      </view>
    </view>

    <!-- 用户详情/编辑弹窗 -->
    <view v-if="editingUser" class="modal-mask" @tap="editingUser=null">
      <view class="modal-card" @tap.stop>
        <text class="modal-title">用户信息</text>
        <view class="detail-row"><text class="dl">用户名</text><text class="dv">{{editingUser.username}}</text></view>
        <view class="detail-row"><text class="dl">角色</text><text class="dv">{{roleLabel(editingUser.role)}}</text></view>
        <view class="detail-row edit-row"><text class="dl">昵称</text><input class="dv-input" v-model="editForm.nickname" /></view>
        <view class="detail-row edit-row"><text class="dl">手机号</text><input class="dv-input" v-model="editForm.phone" /></view>
        <view class="detail-row edit-row"><text class="dl">学号</text><input class="dv-input" v-model="editForm.studentNo" /></view>
        <view v-if="editingUser.role!=='ADMIN'" class="detail-row edit-row"><text class="dl">信用分</text><input class="dv-input" type="number" v-model.number="editForm.creditScore" /></view>
        <view v-if="editingUser.role!=='ADMIN'" class="detail-row edit-row"><text class="dl">钱包余额</text><input class="dv-input" type="digit" v-model.number="editForm.walletBalance" /></view>
        <view v-if="editingUser.role==='STUDENT'" class="detail-row edit-row"><text class="dl">冻结金额</text><input class="dv-input" type="digit" v-model.number="editForm.frozenAmount" /></view>
        <view class="modal-actions">
          <text class="modal-cancel" @tap="editingUser=null">关闭</text>
          <text class="modal-confirm" @tap="saveUser">保存修改</text>
        </view>
      </view>
    </view>
  </view>
</template>
<script setup lang="ts">
import { ref, reactive, computed, onMounted } from 'vue'
import { fetchAdminUsers, updateUserStatus, updateAdminUser } from '../../api/index'
import type { LoginUser } from '../../api/types'
import { displayName } from '../../utils/format'
const list=ref<LoginUser[]>([]); const kw=ref(''); const editingUser=ref<LoginUser|null>(null)
const editForm=reactive({nickname:'',phone:'',studentNo:'',creditScore:0,walletBalance:0,frozenAmount:0})
// 过滤掉管理员
const filteredList=computed(()=>list.value.filter(u=>u.role!=='ADMIN'&&(displayName(u).includes(kw.value)||(u.username||'').includes(kw.value)||(u.nickname||'').includes(kw.value)||(u.studentNo||'').includes(kw.value)||(u.phone||'').includes(kw.value))))
function roleLabel(r:string){return ({STUDENT:'学生',RUNNER:'跑腿员',ADMIN:'管理员'} as any)[r]||r}
async function load(){try{list.value=await fetchAdminUsers()}catch(e:any){}}
function openDetail(u:LoginUser){
  editingUser.value=u
  editForm.nickname=u.nickname||''
  editForm.phone=u.phone||''
  editForm.studentNo=u.studentNo||''
  editForm.creditScore=Number(u.creditScore||0)
  editForm.walletBalance=Number(u.walletBalance||0)
  editForm.frozenAmount=Number(u.frozenAmount||0)
}
async function saveUser(){
  if(!editingUser.value)return
  try{
    await updateAdminUser(editingUser.value.id,{
      nickname:editForm.nickname,
      phone:editForm.phone,
      studentNo:editForm.studentNo,
      role:editingUser.value.role,
      status:editingUser.value.status,
      creditScore:editingUser.value.role!=='ADMIN'?editForm.creditScore:undefined,
      walletBalance:editingUser.value.role!=='ADMIN'?editForm.walletBalance:undefined,
      frozenAmount:editingUser.value.role==='STUDENT'?editForm.frozenAmount:undefined,
    } as any)
    uni.showToast({title:'修改已保存',icon:'success'})
    editingUser.value=null
    load()
  }catch(e:any){uni.showToast({title:e.message||'保存失败',icon:'error'})}
}
async function toggleStatus(u:LoginUser){
  const newStatus=u.status==='ACTIVE'?'DISABLED':'ACTIVE'
  const label=newStatus==='ACTIVE'?'恢复':'禁用'
  uni.showModal({title:'确认操作',content:`确定${label}用户「${displayName(u)}」？`,success:async(res)=>{
    if(res.confirm){try{await updateUserStatus(u.id,newStatus);u.status=newStatus as any}catch(e:any){uni.showToast({title:e.message,icon:'error'})}}
  }})
}
onMounted(()=>load())
</script>
<style scoped>
.page{background:#F5F5F5;min-height:100vh;padding-bottom:40rpx}
.top-bar{padding:20rpx 30rpx;background:#FFF}.title{font-size:32rpx;font-weight:700}
.search-bar{display:flex;align-items:center;margin:16rpx 24rpx;padding:12rpx 20rpx;background:#FFF;border-radius:32rpx;font-size:28rpx}.s-input{flex:1;margin-left:12rpx;font-size:26rpx}
.user-card{display:flex;justify-content:space-between;align-items:center;margin:8rpx 24rpx;background:#FFF;padding:24rpx;border-radius:12rpx}
.u-left{display:flex;flex-direction:column;gap:8rpx;flex:1}
.u-name{font-size:28rpx;font-weight:600;color:#333}
.u-tags{display:flex;gap:10rpx;align-items:center}
.u-role{font-size:22rpx;padding:2rpx 14rpx;border-radius:8rpx}
.r-STUDENT{background:#E3F2FD;color:#1976D2}.r-RUNNER{background:#FFF3E0;color:#E65100}
.u-status{font-size:22rpx;padding:2rpx 14rpx;border-radius:8rpx}
.st-active{background:#E8F5E9;color:#34C759}.st-disabled{background:#FFF1F0;color:#FF6B6B}
.u-phone{font-size:24rpx;color:#999}
.u-right{display:flex;align-items:center;gap:16rpx}
.u-action{font-size:24rpx;font-weight:600;padding:8rpx 20rpx;border-radius:20rpx}
.u-action.danger{background:#FFF1F0;color:#FF6B6B}
.u-action.primary{background:#E8F5E9;color:#34C759}
.u-arrow{font-size:32rpx;color:#CCC}
/* 编辑弹窗 */
.modal-mask{position:fixed;top:0;left:0;right:0;bottom:0;background:rgba(0,0,0,.4);display:flex;align-items:center;justify-content:center;z-index:100}
.modal-card{width:620rpx;max-height:85vh;overflow-y:auto;background:#FFF;border-radius:24rpx;padding:36rpx}
.modal-title{font-size:32rpx;font-weight:700;text-align:center;display:block;margin-bottom:28rpx;color:#333}
.detail-row{display:flex;justify-content:space-between;align-items:center;padding:16rpx 0;border-bottom:1rpx solid #F5F5F5;gap:20rpx}
.detail-row.edit-row{padding:12rpx 0}
.dl{font-size:24rpx;color:#888;flex-shrink:0}.dv{font-size:26rpx;color:#333}
.dv-input{flex:1;text-align:right;font-size:26rpx;color:#333;height:56rpx}
.modal-actions{display:flex;justify-content:flex-end;gap:30rpx;margin-top:30rpx}
.modal-cancel{font-size:28rpx;color:#999;padding:10rpx 20rpx}
.modal-confirm{font-size:28rpx;color:#FFC300;font-weight:700;padding:10rpx 20rpx}
</style>
