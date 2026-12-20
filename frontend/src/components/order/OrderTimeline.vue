<script setup lang="ts">
/**
 * 订单状态时间线组件。
 *
 * 既展示真正的状态流转，也展示“状态不变但新增备注”的轻量沟通记录。
 */
import type { ErrandOrder, OrderStatusLog } from '../../api/types'
import { formatDate } from '../../utils/format'
import { statusText, statusType } from '../../utils/orderStatus'

defineProps<{
  logs: OrderStatusLog[]
  currentStatus?: string
  order?: ErrandOrder
}>()
</script>

<template>
  <el-timeline>
    <el-timeline-item
      v-for="log in logs"
      :key="log.id"
      :timestamp="formatDate(log.createTime)"
      :type="currentStatus && log.toStatus === currentStatus ? 'primary' : statusType(log.toStatus, order)"
      :hollow="!(currentStatus && log.toStatus === currentStatus)"
    >
      <template v-if="log.fromStatus === log.toStatus">
        {{ statusText(log.toStatus, order) }} · 状态备注
      </template>
      <template v-else>
        {{ statusText(log.fromStatus, order) || '创建' }} → {{ statusText(log.toStatus, order) }}
      </template>
      <span class="muted">　{{ log.remark }}</span>
    </el-timeline-item>
  </el-timeline>
</template>
