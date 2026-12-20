import { computed, type Ref } from 'vue'
import type { ErrandOrder, LoginUser } from '../api/types'

/**
 * 订单列表派生数据。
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
  const parseTags = (tags?: string) =>
    (tags || '')
      .split(',')
      .map((item) => item.trim())
      .filter(Boolean)

  const taskPool = computed(() => {
    const list = orders.value.filter((item) => {
      const matchStatus = item.status === 'PENDING'
      const matchType = !poolTypeFilter.value || item.type === poolTypeFilter.value
      const matchUrgent = !poolUrgentOnly.value || item.isUrgent === 1
      const matchTag =
        !poolTagFilter.value || parseTags(item.tags).includes(poolTagFilter.value)
      const matchPickupLocation =
        !poolPickupLocationId.value ||
        item.pickupLocationId === Number(poolPickupLocationId.value)
      const matchDeliveryLocation =
        !poolDeliveryLocationId.value ||
        item.deliveryLocationId === Number(poolDeliveryLocationId.value)
      const matchArea =
        !poolAreaFilter.value ||
        item.pickupLocationArea === poolAreaFilter.value ||
        item.deliveryLocationArea === poolAreaFilter.value
      const matchLocationType =
        !poolLocationTypeFilter.value ||
        item.pickupLocationType === poolLocationTypeFilter.value ||
        item.deliveryLocationType === poolLocationTypeFilter.value
      const matchKeyword =
        !orderKeyword.value ||
        [item.title, item.pickupAddress, item.deliveryAddress, item.itemDesc].some(
          (text) => text?.includes(orderKeyword.value),
        )
      return (
        matchStatus &&
        matchType &&
        matchUrgent &&
        matchTag &&
        matchPickupLocation &&
        matchDeliveryLocation &&
        matchArea &&
        matchLocationType &&
        matchKeyword
      )
    })
    return [...list].sort((a, b) => {
      if (poolSort.value === 'feeDesc') return Number(b.fee || 0) - Number(a.fee || 0)
      if (poolSort.value === 'feeAsc') return Number(a.fee || 0) - Number(b.fee || 0)
      if (poolSort.value === 'durationAsc')
        return Number(a.estimatedMinutes || 0) - Number(b.estimatedMinutes || 0)
      if (poolSort.value === 'durationDesc')
        return Number(b.estimatedMinutes || 0) - Number(a.estimatedMinutes || 0)
      if (poolSort.value === 'deadlineAsc')
        return (
          Date.parse(a.deadline || '2999-12-31') - Date.parse(b.deadline || '2999-12-31')
        )
      return (
        Date.parse(b.createTime || '1970-01-01') -
        Date.parse(a.createTime || '1970-01-01')
      )
    })
  })

  const myOrders = computed(() => {
    const id = currentUser.value?.id
    return orders.value.filter((item) => item.requesterId === id || item.runnerId === id)
  })

  const filteredMyOrders = computed(() => {
    return myOrders.value.filter((item) => {
      const matchStatus =
        !myStatusFilter.value || item.status === myStatusFilter.value
      const matchKeyword =
        !orderKeyword.value ||
        [item.orderNo, item.title, item.pickupAddress, item.deliveryAddress, item.itemDesc].some(
          (text) => text?.includes(orderKeyword.value),
        )
      return matchStatus && matchKeyword
    })
  })

  return { taskPool, myOrders, filteredMyOrders }
}
