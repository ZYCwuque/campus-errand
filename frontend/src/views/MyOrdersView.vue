<script setup lang="ts">
/**
 * 我的任务视图：学生查看自己发布的订单，跑腿员查看自己接取的订单。
 *
 * 这里负责筛选和卡片化展示，不直接修改订单状态；
 * 取消、取件、送达、完成、评价、投诉等动作都通过事件回到父组件统一处理。
 */
import { Search } from '@element-plus/icons-vue'
import { computed } from 'vue'
import type { Dispute, ErrandOrder, LoginUser } from '../api/types'
import EmptyState from '../components/common/EmptyState.vue'
import PageHeader from '../components/common/PageHeader.vue'
import OrderCard from '../components/order/OrderCard.vue'
import { statusOptions } from '../utils/constants'

const props = defineProps<{
  currentUser: LoginUser
  orders: ErrandOrder[]
  orderKeyword: string
  myStatusFilter: string
  loading: boolean
  disputesByOrder: Record<number, Dispute[]>
  pendingOrderIds?: Record<number, boolean>
}>()

const quickStatus = computed(() => {
  if (!props.myStatusFilter) return 'ALL'
  if (['PENDING', 'ACCEPTED', 'PICKED_UP', 'DELIVERED'].includes(props.myStatusFilter)) return 'IN_PROGRESS'
  if (props.myStatusFilter === 'COMPLETED') return 'DONE'
  if (['DISPUTED', 'DISPUTE_RESOLVED'].includes(props.myStatusFilter)) return 'DISPUTE'
  return 'ALL'
})

defineEmits<{
  'update:orderKeyword': [value: string]
  'update:myStatusFilter': [value: string]
  cancel: [order: ErrandOrder]
  pickup: [order: ErrandOrder]
  deliver: [order: ErrandOrder]
  complete: [order: ErrandOrder]
  rate: [order: ErrandOrder]
  dispute: [order: ErrandOrder]
  detail: [order: ErrandOrder]
  gotoPrimary: []
}>()
</script>

<template>
  <section class="panel my-task-panel">
    <PageHeader title="我的任务" description="查看我发布或接取的任务，按当前状态继续处理。" />

    <div class="my-task-toolbar">
      <el-input
        :model-value="orderKeyword"
        :prefix-icon="Search"
        placeholder="搜索订单号、标题或地点"
        clearable
        @update:model-value="$emit('update:orderKeyword', String($event))"
      />
      <el-select
        :model-value="myStatusFilter"
        placeholder="状态筛选"
        clearable
        @update:model-value="$emit('update:myStatusFilter', String($event || ''))"
      >
        <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
    </div>

    <div class="quick-status-row">
      <el-tag :type="quickStatus === 'ALL' ? 'primary' : 'info'" class="quick-status-tag" @click="$emit('update:myStatusFilter', '')">全部</el-tag>
      <el-tag :type="quickStatus === 'IN_PROGRESS' ? 'warning' : 'info'" class="quick-status-tag" @click="$emit('update:myStatusFilter', 'PENDING')">进行中</el-tag>
      <el-tag :type="quickStatus === 'DONE' ? 'success' : 'info'" class="quick-status-tag" @click="$emit('update:myStatusFilter', 'COMPLETED')">已完成</el-tag>
      <el-tag :type="quickStatus === 'DISPUTE' ? 'danger' : 'info'" class="quick-status-tag" @click="$emit('update:myStatusFilter', 'DISPUTED')">投诉中</el-tag>
    </div>

    <div class="my-order-grid" v-loading="loading">
      <template v-if="orders.length">
        <OrderCard
          v-for="order in orders"
          :key="order.id"
          :order="order"
          :current-user="currentUser"
          mode="mine"
          :disputes-by-order="disputesByOrder"
          :pending-order-ids="pendingOrderIds"
          @cancel="$emit('cancel', $event)"
          @pickup="$emit('pickup', $event)"
          @deliver="$emit('deliver', $event)"
          @complete="$emit('complete', $event)"
          @rate="$emit('rate', $event)"
          @dispute="$emit('dispute', $event)"
          @view-detail="$emit('detail', $event)"
        />
      </template>
      <div v-else class="my-task-empty-wrap">
        <EmptyState description="你还没有相关任务" />
        <el-button type="primary" @click="$emit('gotoPrimary')">{{ currentUser.role === 'STUDENT' ? '去发布任务' : '去任务大厅' }}</el-button>
      </div>
    </div>
  </section>
</template>
