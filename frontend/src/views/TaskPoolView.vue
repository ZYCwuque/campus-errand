<script setup lang="ts">
/**
 * 任务大厅视图：跑腿员筛选待接单任务，并查看自己的接单资格状态。
 *
 * 组件通过事件把“查看详情/接单/筛选变更”交给父组件处理，
 * 保证列表展示和真实接单接口调用分离，便于复用与测试。
 */
import { RefreshRight, Search } from '@element-plus/icons-vue'
import type { CampusLocation, Dispute, ErrandOrder, LoginUser, RunnerEligibility } from '../api/types'
import EmptyState from '../components/common/EmptyState.vue'
import PageHeader from '../components/common/PageHeader.vue'
import OrderCard from '../components/order/OrderCard.vue'
import { orderTagOptions, taskTypeOptions } from '../utils/constants'

defineProps<{
  taskPool: ErrandOrder[]
  orderKeyword: string
  poolTypeFilter: string
  poolTagFilter: string
  poolUrgentOnly: boolean
  poolSort: string
  loading: boolean
  currentUser: LoginUser
  disputesByOrder: Record<number, Dispute[]>
  runnerEligibility: RunnerEligibility | null
  runnerOrderEligibilityMap?: Record<number, RunnerEligibility>
  campusLocations: CampusLocation[]
  poolPickupLocationId?: number | ''
  poolDeliveryLocationId?: number | ''
  poolAreaFilter?: string
  poolLocationTypeFilter?: string
  pendingOrderIds?: Record<number, boolean>
}>()

defineEmits<{
  'update:orderKeyword': [value: string]
  'update:poolTypeFilter': [value: string]
  'update:poolTagFilter': [value: string]
  'update:poolUrgentOnly': [value: boolean]
  'update:poolSort': [value: string]
  'update:poolPickupLocationId': [value: number | '']
  'update:poolDeliveryLocationId': [value: number | '']
  'update:poolAreaFilter': [value: string]
  'update:poolLocationTypeFilter': [value: string]
  'reset-filters': []
  'view-detail': [order: ErrandOrder]
  accept: [order: ErrandOrder]
}>()
</script>

<template>
  <section class="panel task-pool-panel">
    <PageHeader title="任务大厅" description="选择合适的校园跑腿任务，接单后请及时处理。">
      <template #actions>
        <el-tag type="info">待接单 {{ taskPool.length }}</el-tag>
      </template>
    </PageHeader>

    <el-alert
      v-if="runnerEligibility"
      :type="runnerEligibility.eligible ? 'success' : 'warning'"
      :title="runnerEligibility.eligible
        ? `当前可接单（未完成 ${runnerEligibility.ongoingOrderCount}/3，信用分 ${runnerEligibility.creditScore}）`
        : `当前不可接单：${runnerEligibility.reason}`"
      show-icon
      :closable="false"
      class="notice-alert"
    />

    <div class="task-pool-toolbar">
      <el-input
        :model-value="orderKeyword"
        :prefix-icon="Search"
        placeholder="搜索任务标题、路线或物品说明"
        clearable
        @update:model-value="$emit('update:orderKeyword', String($event))"
      />
      <el-select
        :model-value="poolTypeFilter"
        placeholder="任务类型"
        clearable
        @update:model-value="$emit('update:poolTypeFilter', String($event || ''))"
      >
        <el-option v-for="item in taskTypeOptions" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select
        :model-value="poolTagFilter"
        placeholder="任务标签"
        clearable
        @update:model-value="$emit('update:poolTagFilter', String($event || ''))"
      >
        <el-option v-for="tag in orderTagOptions" :key="tag" :label="tag" :value="tag" />
      </el-select>
      <el-select
        :model-value="poolPickupLocationId || ''"
        placeholder="取件地点"
        clearable
        filterable
        @update:model-value="$emit('update:poolPickupLocationId', Number($event) || '')"
      >
        <el-option v-for="item in campusLocations" :key="`pp-${item.id}`" :label="item.name" :value="item.id" />
      </el-select>
      <el-select
        :model-value="poolDeliveryLocationId || ''"
        placeholder="送达地点"
        clearable
        filterable
        @update:model-value="$emit('update:poolDeliveryLocationId', Number($event) || '')"
      >
        <el-option v-for="item in campusLocations" :key="`pd-${item.id}`" :label="item.name" :value="item.id" />
      </el-select>
      <el-switch
        :model-value="poolUrgentOnly"
        active-text="只看加急"
        @update:model-value="$emit('update:poolUrgentOnly', Boolean($event))"
      />
      <el-select :model-value="poolSort" placeholder="排序方式" @update:model-value="$emit('update:poolSort', String($event))">
        <el-option label="报酬从高到低" value="feeDesc" />
        <el-option label="报酬从低到高" value="feeAsc" />
        <el-option label="预计耗时短优先" value="durationAsc" />
        <el-option label="预计耗时长优先" value="durationDesc" />
        <el-option label="发布时间最新" value="newest" />
      </el-select>
      <el-button :icon="RefreshRight" @click="$emit('reset-filters')">重置筛选</el-button>
    </div>

    <div class="order-grid" v-loading="loading">
      <EmptyState v-if="taskPool.length === 0" description="暂无符合条件的待接单任务，可以调整筛选条件或稍后刷新" />
      <OrderCard
        v-for="order in taskPool"
        :key="order.id"
        :order="order"
        :current-user="currentUser"
        mode="pool"
        :disputes-by-order="disputesByOrder"
        :runner-eligible="runnerEligibility?.eligible ?? true"
        :runner-ineligible-reason="runnerEligibility?.reason || ''"
        :order-eligibility="runnerOrderEligibilityMap?.[order.id]"
        :pending-order-ids="pendingOrderIds"
        @view-detail="$emit('view-detail', $event)"
        @accept="$emit('accept', $event)"
      />
    </div>
  </section>
</template>
