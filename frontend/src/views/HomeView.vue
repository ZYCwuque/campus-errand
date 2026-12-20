<script setup lang="ts">
/**
 * 首页工作台：根据学生、跑腿员、管理员三种角色展示不同待办、统计和快捷入口。
 *
 * 页面不直接请求后端，而是使用父组件传入的订单、钱包、公告等数据计算“当前该做什么”，
 * 这样首页刷新逻辑和全局数据加载逻辑保持一致。
 */
import type { Announcement, LoginUser, SummaryItem } from '../api/types'
import SummaryCard from '../components/common/SummaryCard.vue'
import { formatMoney } from '../utils/format'

defineProps<{
  currentUser: LoginUser
  summaryCards: SummaryItem[]
  roleInsights: SummaryItem[]
  announcements: Announcement[]
  todos: Array<{ title: string; type: 'warning' | 'info' | 'success' | 'error'; description?: string }>
  quickActions: Array<{ key: string; label: string; description: string; type?: 'primary' | 'success' | 'warning' | 'info' }>
}>()

defineEmits<{
  selectView: [view: string]
  quickAction: [key: string]
  refreshHome: []
}>()
</script>

<template>
  <section class="home-stack">
    <section class="home-hero-card">
      <div class="home-hero-main">
        <h2 class="home-hero-title">
          <template v-if="currentUser.role === 'STUDENT'">你好，{{ currentUser.nickname }}，今天需要帮忙跑腿吗？</template>
          <template v-else-if="currentUser.role === 'RUNNER'">你好，{{ currentUser.nickname }}，看看附近有没有顺路任务。</template>
          <template v-else>平台运营总览</template>
        </h2>
        <p class="home-hero-sub">
          <template v-if="currentUser.role === 'ADMIN'">管理员身份：请优先关注待处理投诉与平台活跃度。</template>
          <template v-else>先看待办，再一键进入关键操作，效率会更高。</template>
        </p>
      </div>
      <div class="home-hero-meta">
        <el-tag effect="plain">{{ currentUser.role }}</el-tag>
        <el-tag v-if="currentUser.role !== 'ADMIN'" type="success">信用分 {{ currentUser.creditScore }}</el-tag>
        <el-tag type="info">{{ currentUser.role === 'RUNNER' ? '可提现' : '钱包' }} {{ formatMoney(currentUser.walletBalance) }}</el-tag>
      </div>
    </section>

    <div class="summary-grid">
      <SummaryCard v-for="card in summaryCards" :key="card.label" :label="card.label" :value="card.value" />
    </div>

    <section class="home-todo-panel panel">
      <div class="home-section-head">
        <h3>待办提醒</h3>
        <el-button text @click="$emit('refreshHome')">刷新数据</el-button>
      </div>
      <el-alert
        v-for="(todo, idx) in todos"
        :key="`${todo.title}-${idx}`"
        class="home-todo-item"
        :title="todo.title"
        :description="todo.description"
        :type="todo.type"
        show-icon
        :closable="false"
      />
      <el-empty v-if="!todos.length" description="当前没有紧急待办，状态良好。" :image-size="68" />
    </section>

    <section class="home-quick-panel panel">
      <div class="home-section-head">
        <h3>快捷入口</h3>
      </div>
      <div :class="['quick-grid', { 'is-student-quick': currentUser.role === 'STUDENT' }]">
        <button
          v-for="item in quickActions"
          :key="item.key"
          class="quick-card"
          type="button"
          @click="$emit('quickAction', item.key)"
        >
          <strong>{{ item.label }}</strong>
          <span>{{ item.description }}</span>
        </button>
      </div>
    </section>

    <div v-if="roleInsights.length" class="insight-strip">
      <div v-for="item in roleInsights" :key="item.label" :class="['insight-item', `is-${item.tone || 'normal'}`]">
        <span>{{ item.label }}</span>
        <strong>{{ item.value }}</strong>
      </div>
    </div>

    <section class="home-announcement panel" v-if="announcements.length">
      <div class="home-section-head">
        <h3>公告</h3>
      </div>
      <el-alert
        class="notice-alert"
        :title="announcements[0].title"
        :description="announcements[0].content"
        type="info"
        show-icon
        :closable="false"
      />
    </section>

    <section class="panel" v-if="currentUser.role !== 'ADMIN'">
      <div class="panel-head">
        <div>
          <h2>{{ currentUser.role === 'STUDENT' ? '学生工作台' : '跑腿员工作台' }}</h2>
          <p>{{ currentUser.role === 'STUDENT' ? '发布任务、查看进度、管理钱包和信用分。' : '查看可接任务、管理接单进度和收益。' }}</p>
        </div>
        <el-button type="primary" @click="$emit('selectView', currentUser.role === 'STUDENT' ? 'publish' : 'pool')">
          {{ currentUser.role === 'STUDENT' ? '去发布任务' : '去任务大厅' }}
        </el-button>
      </div>
    </section>
  </section>
</template>
