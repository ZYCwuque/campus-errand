<script setup lang="ts">
/**
 * 消息中心视图：展示当前登录用户的站内通知，并支持分页、单条已读、全部已读。
 *
 * 通知内容来自普通 HTTP 查询，不依赖 WebSocket；
 * 和订单相关的消息可由父组件进一步跳转到订单详情。
 */
import { Bell, Check } from '@element-plus/icons-vue'
import type { LoginUser, NotificationItem } from '../api/types'
import PageHeader from '../components/common/PageHeader.vue'
import { formatDate } from '../utils/format'

defineProps<{
  currentUser: LoginUser
  notifications: NotificationItem[]
  total: number
  page: number
  size: number
  loading: boolean
}>()

defineEmits<{
  'update:page': [value: number]
  'update:size': [value: number]
  read: [item: NotificationItem]
  readAll: []
  openRelated: [item: NotificationItem]
}>()

function typeText(type: string) {
  const map: Record<string, string> = {
    SYSTEM: '系统',
    ORDER: '订单',
    WALLET: '钱包',
    CREDIT: '信用分',
    DISPUTE: '投诉',
    RISK: '风险',
    ANNOUNCEMENT: '公告',
  }
  return map[type] || type
}

function typeTag(type: string): 'info' | 'success' | 'warning' | 'danger' | 'primary' {
  const map: Record<string, 'info' | 'success' | 'warning' | 'danger' | 'primary'> = {
    SYSTEM: 'info',
    ORDER: 'primary',
    WALLET: 'success',
    CREDIT: 'warning',
    DISPUTE: 'danger',
    RISK: 'danger',
    ANNOUNCEMENT: 'success',
  }
  return map[type] || 'info'
}
</script>

<template>
  <section class="panel">
    <PageHeader title="消息中心" description="查看系统消息、订单动态、投诉处理和信用分提醒。">
      <template #actions>
        <el-button :icon="Check" @click="$emit('readAll')">全部标记已读</el-button>
      </template>
    </PageHeader>

    <div class="notification-list" v-loading="loading">
      <el-empty v-if="!notifications.length" description="暂无消息通知，后续动态会第一时间在这里提醒你。" />
      <article
        v-for="item in notifications"
        v-else
        :key="item.id"
        class="notification-card"
        :class="{ 'is-unread': item.isRead === 0 }"
      >
        <header class="notification-head">
          <div class="notification-title-wrap">
            <el-icon><Bell /></el-icon>
            <strong>{{ item.title }}</strong>
            <el-tag size="small" :type="typeTag(item.type)" effect="plain">{{ typeText(item.type) }}</el-tag>
            <el-tag v-if="item.isRead === 0" size="small" type="danger">未读</el-tag>
            <el-tag v-else size="small" type="info">已读</el-tag>
          </div>
          <span class="muted">{{ formatDate(item.createTime) }}</span>
        </header>
        <p class="notification-content">{{ item.content }}</p>
        <div class="notification-actions">
          <el-button
            v-if="item.isRead === 0"
            size="small"
            type="primary"
            plain
            @click="$emit('read', item)"
          >
            标记已读
          </el-button>
          <el-button
            v-if="item.relatedType === 'ORDER' && item.relatedId"
            size="small"
            @click="$emit('openRelated', item)"
          >
            查看关联订单
          </el-button>
        </div>
      </article>
    </div>

    <div class="notification-pagination">
      <el-pagination
        background
        layout="total, prev, pager, next, sizes"
        :total="total"
        :current-page="page"
        :page-size="size"
        :page-sizes="[5, 10, 20]"
        @current-change="$emit('update:page', $event)"
        @size-change="$emit('update:size', $event)"
      />
    </div>
  </section>
</template>
