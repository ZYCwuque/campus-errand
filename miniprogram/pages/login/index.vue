<template>
  <view class="login-page">
    <view class="login-header">
      <text class="logo">{{ roleIcon }}</text>
      <text class="title">{{ appName }}</text>
      <text class="subtitle">{{ isRegister ? '创建新账号' : '欢迎回来' }}</text>
    </view>

    <!-- 登录表单 -->
    <view v-if="!isRegister" class="login-form">
      <view class="form-item">
        <text class="label">账号</text>
        <input class="input" v-model="username" placeholder="请输入用户名" placeholder-style="color:#ccc" />
      </view>
      <view class="form-item">
        <text class="label">密码</text>
        <input class="input" v-model="password" type="password" placeholder="请输入密码" placeholder-style="color:#ccc" />
      </view>
      <button class="login-btn" :loading="loading" @tap="handleLogin">登 录</button>
      <view class="switch-text" @tap="isRegister=true">没有账号？立即注册</view>
    </view>

    <!-- 注册表单 -->
    <view v-if="isRegister" class="login-form">
      <view class="form-item">
        <text class="label">账号</text>
        <input class="input" v-model="regForm.username" placeholder="设置用户名" placeholder-style="color:#ccc" />
      </view>
      <view class="form-item">
        <text class="label">密码</text>
        <input class="input" v-model="regForm.password" type="password" placeholder="设置密码" placeholder-style="color:#ccc" />
      </view>
      <view class="form-item">
        <text class="label">昵称</text>
        <input class="input" v-model="regForm.nickname" placeholder="输入昵称" placeholder-style="color:#ccc" />
      </view>
      <view class="form-item" v-if="regRole==='STUDENT'">
        <text class="label">学号</text>
        <input class="input" v-model="regForm.studentNo" placeholder="输入学号(选填)" placeholder-style="color:#ccc" />
      </view>
      <view class="form-item">
        <text class="label">手机号</text>
        <input class="input" v-model="regForm.phone" placeholder="输入手机号(选填)" placeholder-style="color:#ccc" />
      </view>
      <view class="role-select">
        <text
          v-for="item in roleOptions"
          :key="item.value"
          class="role-option"
          :class="{active: regRole===item.value}"
          @tap="regRole=item.value"
        >{{ item.label }}</text>
      </view>
      <text class="role-notice">注册身份：<text class="role-highlight">{{ currentRegRoleLabel }}</text></text>
      <button class="login-btn" :loading="loading" @tap="handleRegister">注 册</button>
      <view class="switch-text" @tap="isRegister=false">已有账号？去登录</view>
    </view>

    <!-- 演示账号提示 -->
    <view class="demo-accounts">
      <text class="demo-title">演示账号</text>
      <view v-for="account in demoAccounts" :key="account.username" class="demo-item" @tap="fillAccount(account.username, '123456')">
        <text>{{ account.icon }} {{ account.label }}：{{ account.accountLabel }} / 密码 123456</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { computed, ref, reactive } from 'vue'
import { login, register } from '../../api/index'
import type { LoginUser } from '../../api/types'

const role = ref('STUDENT')
const appName = ref('校园跑腿')
const roleIcon = ref('🛵')

const username = ref('')
const password = ref('')
const loading = ref(false)
const isRegister = ref(false)
const regRole = ref<'STUDENT' | 'RUNNER'>('STUDENT')

const regForm = reactive({ username:'', password:'', nickname:'', phone:'', studentNo:'' })

const demoAccounts = [
  { label: '学生', accountLabel: '学生演示账号', username: 'student', icon: '🎓' },
  { label: '跑腿员', accountLabel: '跑腿员演示账号', username: 'runner2', icon: '🏃' },
  { label: '管理员', accountLabel: '管理员演示账号', username: 'admin', icon: '⚙️' },
]
const roleOptions = [
  { label: '学生', value: 'STUDENT' },
  { label: '跑腿员', value: 'RUNNER' },
] as const
const currentRegRoleLabel = computed(() => roleOptions.find(item => item.value === regRole.value)?.label || '学生')

function fillAccount(u: string, p: string) { username.value = u; password.value = p }

async function handleLogin() {
  if (!username.value || !password.value) { uni.showToast({ title:'请输入账号和密码', icon:'none' }); return }
  loading.value = true
  try {
    const user: LoginUser = await login({ username: username.value, password: password.value })
    role.value = user.role || 'STUDENT'
    uni.setStorageSync('currentUser', JSON.stringify(user))
    if (user.token) uni.setStorageSync('token', user.token)
    uni.showToast({ title:'登录成功', icon:'success' })
    setTimeout(() => { uni.reLaunch({ url:'/pages/index/index' }) }, 500)
  } catch (e: any) { uni.showToast({ title:e.message||'登录失败', icon:'error' }) }
  finally { loading.value = false }
}

async function handleRegister() {
  if (!regForm.username || !regForm.password) { uni.showToast({ title:'请填写账号和密码', icon:'none' }); return }
  if (!regForm.nickname) { uni.showToast({ title:'请填写昵称', icon:'none' }); return }
  loading.value = true
  try {
    const user: LoginUser = await register({
      username: regForm.username, password: regForm.password,
      nickname: regForm.nickname, role: regRole.value,
      phone: regForm.phone||undefined, studentNo: regForm.studentNo||undefined,
    })
    uni.setStorageSync('currentUser', JSON.stringify(user))
    if (user.token) uni.setStorageSync('token', user.token)
    uni.showToast({ title:'注册成功', icon:'success' })
    setTimeout(() => { uni.reLaunch({ url:'/pages/index/index' }) }, 500)
  } catch (e: any) { uni.showToast({ title:e.message||'注册失败', icon:'error' }) }
  finally { loading.value = false }
}
</script>

<style scoped>
.login-page { min-height:100vh; background:linear-gradient(180deg,#FFC300 0%,#FFB000 50%,#FF9500 100%); display:flex; flex-direction:column; align-items:center; padding:80rpx 60rpx 0 }
.login-header { display:flex; flex-direction:column; align-items:center; margin-bottom:40rpx }
.logo { font-size:80rpx; margin-bottom:16rpx }
.title { font-size:44rpx; font-weight:bold; color:#333 }
.subtitle { font-size:24rpx; color:rgba(0,0,0,.5); margin-top:8rpx }
.login-form { width:100%; background:#fff; border-radius:20rpx; padding:44rpx 36rpx; box-shadow:0 8rpx 30rpx rgba(0,0,0,.08) }
.form-item { display:flex; align-items:center; border-bottom:1rpx solid #eee; padding:18rpx 0; margin-bottom:16rpx }
.label { width:100rpx; font-size:26rpx; color:#333; flex-shrink:0 }
.input { flex:1; height:56rpx; font-size:26rpx }
.role-notice { display:block; text-align:center; font-size:24rpx; color:#999; margin:12rpx 0 }
.role-highlight { color:#FF9500; font-weight:600 }
.role-select { display:flex; gap:12rpx; margin:22rpx 0 10rpx }
.role-option { flex:1; text-align:center; padding:14rpx 0; border-radius:16rpx; background:#F5F5F5; color:#666; font-size:24rpx }
.role-option.active { background:#FFF3BF; color:#333; font-weight:700 }
.login-btn { width:100%; height:84rpx; line-height:84rpx; background:linear-gradient(135deg,#FFC300,#FFB000); color:#333; font-size:30rpx; font-weight:700; border-radius:42rpx; margin-top:30rpx; border:none }
.switch-text { text-align:center; font-size:26rpx; color:#FF9500; margin-top:24rpx }
.demo-accounts { width:100%; margin-top:40rpx; margin-bottom:60rpx }
.demo-title { color:rgba(0,0,0,.5); font-size:24rpx; margin-bottom:12rpx; display:block }
.demo-item { background:rgba(255,255,255,.3); border-radius:12rpx; padding:14rpx 24rpx; margin-bottom:10rpx }
.demo-item text { color:#333; font-size:24rpx }
</style>
