import { reactive } from 'vue'
import type { Dispute, DisputeDetail, ErrandOrder, OrderStatusLog } from '../api/types'

/**
 * 全局弹窗状态集中管理。
 *
 * App.vue 同时挂载评价、投诉、充值、提现、公告、处理投诉、订单详情等多个弹窗。
 * 这里把 visible/form/currentOrder 统一收口，避免 App.vue 到处散落弹窗状态。
 */
export function useDialogs() {
  const ratingDialog = reactive({
    visible: false,
    order: null as ErrandOrder | null,
    score: 5,
    content: '',
  })

  const disputeDialog = reactive({
    visible: false,
    order: null as ErrandOrder | null,
    reason: '',
  })

  const resolveDialog = reactive({
    visible: false,
    dispute: null as Dispute | null,
    responsibility: '跑腿员责任',
    result: '',
  })

  const rechargeDialog = reactive({
    visible: false,
    amount: 20,
  })

  const withdrawDialog = reactive({
    visible: false,
    amount: 20,
  })

  const announcementDialog = reactive({
    visible: false,
    title: '',
    content: '',
  })

  const orderDetailDialog = reactive({
    visible: false,
    loading: false,
    order: null as ErrandOrder | null,
    logs: [] as OrderStatusLog[],
    disputes: [] as Dispute[],
  })

  const disputeDetailDialog = reactive({
    visible: false,
    loading: false,
    detail: null as DisputeDetail | null,
  })

  function openRating(order: ErrandOrder) {
    ratingDialog.order = order
    ratingDialog.score = 5
    ratingDialog.content = ''
    ratingDialog.visible = true
  }

  function openDispute(order: ErrandOrder) {
    disputeDialog.order = order
    disputeDialog.reason = ''
    disputeDialog.visible = true
  }

  function openResolve(dispute: Dispute) {
    resolveDialog.dispute = dispute
    resolveDialog.responsibility = '跑腿员责任'
    resolveDialog.result = '经核实投诉成立，跑腿员存在履约问题。'
    resolveDialog.visible = true
  }

  function resetDialogs() {
    ratingDialog.visible = false
    disputeDialog.visible = false
    resolveDialog.visible = false
    rechargeDialog.visible = false
    withdrawDialog.visible = false
    announcementDialog.visible = false
    orderDetailDialog.visible = false
    disputeDetailDialog.visible = false
  }

  return {
    ratingDialog,
    disputeDialog,
    resolveDialog,
    rechargeDialog,
    withdrawDialog,
    announcementDialog,
    orderDetailDialog,
    disputeDetailDialog,
    openRating,
    openDispute,
    openResolve,
    resetDialogs,
  }
}
