<script setup lang="ts">
/**
 * 左侧导航栏。
 *
 * 导航项由父组件按当前角色计算后传入，因此学生、跑腿员、管理员看到的菜单可以不同。
 */
import { User } from '@element-plus/icons-vue'
import type { LoginUser, NavItem } from '../../api/types'

defineProps<{
  activeView: string
  currentUser: LoginUser
  navItems: NavItem[]
  roleLabel: string
  hasCreditScore: boolean
}>()

defineEmits<{
  select: [index: string]
}>()
</script>

<template>
  <aside class="sidebar">
    <div class="brand">
      <div class="brand-mark">CE</div>
      <div>
        <strong>校园跑腿代取</strong>
        <span>Campus Errand</span>
      </div>
    </div>

    <el-menu :default-active="activeView" class="nav-menu" @select="$emit('select', $event)">
      <el-menu-item v-for="item in navItems" :key="item.index" :index="item.index">
        <el-icon><component :is="item.icon" /></el-icon>
        <span>{{ item.label }}</span>
      </el-menu-item>
    </el-menu>

    <div class="user-panel">
      <el-icon><User /></el-icon>
      <div>
        <strong>{{ currentUser.nickname }}</strong>
        <span>{{ roleLabel }}<template v-if="hasCreditScore"> · 信用 {{ currentUser.creditScore }}</template></span>
      </div>
    </div>
  </aside>
</template>
