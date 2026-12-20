<script setup lang="ts">
/**
 * 顶部工具栏。
 *
 * 提供消息入口、全局刷新和退出登录按钮；实际刷新/退出逻辑由父组件处理。
 */
import { Bell, Refresh, SwitchButton } from '@element-plus/icons-vue'

defineProps<{
  unreadCount: number
}>()

defineEmits<{
  refresh: []
  openNotifications: []
  logout: []
}>()
</script>

<template>
  <header class="topbar">
    <div>
      <h1>校园即时互助跑腿平台</h1>
      <p>从发布、接单、资金冻结、配送确认到评价投诉，形成真实业务闭环。</p>
    </div>
    <div class="topbar-actions">
      <el-badge :value="unreadCount" :hidden="!unreadCount" :max="99">
        <el-button :icon="Bell" @click="$emit('openNotifications')">消息</el-button>
      </el-badge>
      <el-button :icon="Refresh" @click="$emit('refresh')">刷新</el-button>
      <el-button :icon="SwitchButton" @click="$emit('logout')">退出</el-button>
    </div>
  </header>
</template>
