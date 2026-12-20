import { computed, type Ref } from 'vue'
import type { ErrandOrder, LoginUser } from '../api/types'

/**
 * 订单列表派生数据。
 *
 * 后端返回的是当前用户可见订单集合；这里根据页面筛选条件计算：
 * 1. 跑腿员任务大厅 taskPool
 * 2. 当前用户相关订单 myOrders
 * 3. 我的任务筛选结果 filteredMyOrders
 */
export function useOrders(
  orders: Ref<ErrandOrder[]>,
  currentUser: Ref<LoginUser | null>,
  orderKeyword: Ref<string>,
  myStatusFilter: Ref<string>,
  poolTypeFilter: Ref<string>,
  poolTagFilter: Ref<string>,
  poolUrgentOnly: Ref<boolean>,
  poolSort: Ref<string>,
  poolPickupLocationId: Ref<number | ''>,
  poolDeliveryLocationId: Ref<number | ''>,
  poolAreaFilter: Ref<string>,
  poolLocationTypeFilter: Ref<string>,
) {
  // tags 在后端以逗号分隔字符串保存，前端筛选时统一拆成数组。
  const parseTags = (tags?: string) => (tags || '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean)

  const taskPool = computed(() => {
    // 任务大厅只展示待接单订单，再叠加类型、标签、加急、地点和关键词筛选。
    const list = orders.value.filter((item) => {
      const matchStatus = item.status === 'PENDING'
      const matchType = !poolTypeFilter.value || item.type === poolTypeFilter.value
      const matchUrgent = !poolUrgentOnly.value || item.isUrgent === 1
      const matchTag = !poolTagFilter.value || parseTags(item.tags).includes(poolTagFilter.value)
      const matchPickupLocation = !poolPickupLocationId.value || item.pickupLocationId === Number(poolPickupLocationId.value)
      const matchDeliveryLocation = !poolDeliveryLocationId.value || item.deliveryLocationId === Number(poolDeliveryLocationId.value)
      const matchArea = !poolAreaFilter.value || item.pickupLocationArea === poolAreaFilter.value || item.deliveryLocationArea === poolAreaFilter.value
      const matchLocationType = !poolLocationTypeFilter.value || item.pickupLocationType === poolLocationTypeFilter.value || item.deliveryLocationType === poolLocationTypeFilter.value
      const matchKeyword = !orderKeyword.value || [item.title, item.pickupAddress, item.deliveryAddress, item.itemDesc]
        .some((text) => text?.includes(orderKeyword.value))
      return matchStatus && matchType && matchUrgent && matchTag && matchPickupLocation && matchDeliveryLocation && matchArea && matchLocationType && matchKeyword
    })
    return [...list].sort((a, b) => {
      if (poolSort.value === 'feeDesc') return Number(b.fee || 0) - Number(a.fee || 0)
      if (poolSort.value === 'feeAsc') return Number(a.fee || 0) - Number(b.fee || 0)
      if (poolSort.value === 'durationAsc') return Number(a.estimatedMinutes || 0) - Number(b.estimatedMinutes || 0)
      if (poolSort.value === 'durationDesc') return Number(b.estimatedMinutes || 0) - Number(a.estimatedMinutes || 0)
      if (poolSort.value === 'deadlineAsc') return Date.parse(a.deadline || '2999-12-31') - Date.parse(b.deadline || '2999-12-31')
      return Date.parse(b.createTime || '1970-01-01') - Date.parse(a.createTime || '1970-01-01')
    })
  })

  const myOrders = computed(() => {
    // 我的任务包括“我发布的”和“我接取的”两类订单。
    const id = currentUser.value?.id
    return orders.value.filter((item) => item.requesterId === id || item.runnerId === id)
  })

  const filteredMyOrders = computed(() => {
    return myOrders.value.filter((item) => {
      const matchStatus = !myStatusFilter.value || item.status === myStatusFilter.value
      const matchKeyword = !orderKeyword.value || [item.orderNo, item.title, item.pickupAddress, item.deliveryAddress, item.itemDesc]
        .some((text) => text?.includes(orderKeyword.value))
      return matchStatus && matchKeyword
    })
  })

  return {
    taskPool,
    myOrders,
    filteredMyOrders,
  }
}
