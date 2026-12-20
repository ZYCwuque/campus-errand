<script setup lang="ts">
/**
 * 统一订单状态标签。
 *
 * 状态文案和颜色集中在 utils/orderStatus 中维护，避免不同页面出现同一状态不同说法。
 */
import type { Dispute, ErrandOrder } from '../../api/types'
import { statusText, statusType } from '../../utils/orderStatus'

const props = defineProps<{
  status: string
  order?: ErrandOrder
  currentUserId?: number
  disputesByOrder?: Record<number, Dispute[]>
}>()
</script>

<template>
  <el-tag :type="statusType(status, order, { currentUserId: props.currentUserId, disputesByOrder: props.disputesByOrder })">
    {{ statusText(status, order, { currentUserId: props.currentUserId, disputesByOrder: props.disputesByOrder }) }}
  </el-tag>
</template>
