<script setup lang="ts">
/**
 * 钱包视图：按学生/跑腿员角色展示钱包或收益账户、流水和信用分记录。
 *
 * 流水类型筛选只在前端做本地过滤，不额外请求接口；
 * 充值/提现动作交给父组件打开统一弹窗。
 */
import { computed, ref, watch } from 'vue'
import { Money } from '@element-plus/icons-vue'
import type { CreditScoreLog, LoginUser, WalletTransaction } from '../api/types'
import PageHeader from '../components/common/PageHeader.vue'
import WalletSummaryCard from '../components/common/WalletSummaryCard.vue'
import { formatDate, formatMoney, txText } from '../utils/format'

const props = defineProps<{
  currentUser: LoginUser
  walletRecords: WalletTransaction[]
  creditLogs: CreditScoreLog[]
}>()

defineEmits<{
  recharge: []
  withdraw: []
}>()

const activeTab = ref<'wallet' | 'credit'>('wallet')
const txFilter = ref<'ALL' | 'RECHARGE' | 'FREEZE' | 'REFUND' | 'SETTLEMENT' | 'WITHDRAW' | 'PAY'>('ALL')
const isRunner = computed(() => props.currentUser.role === 'RUNNER')
const pageTitle = computed(() => (isRunner.value ? '我的收益' : '我的钱包'))
const pageDescription = computed(() => (
  isRunner.value
    ? '查看跑腿收益、提现记录和信用分变化。'
    : '查看余额、冻结金额、账单流水和信用分变化。'
))
const balanceLabel = computed(() => (isRunner.value ? '可提现收益' : '可用余额'))
const balanceHint = computed(() => (isRunner.value ? '完成订单结算后可申请提现' : '可用于发布任务与支付费用'))
const balanceColumnLabel = computed(() => (isRunner.value ? '账户余额' : '交易后余额'))

const roleText = computed(() => {
  const map: Record<string, string> = {
    STUDENT: '学生',
    RUNNER: '跑腿员',
    ADMIN: '管理员',
  }
  return map[props.currentUser.role] || props.currentUser.role
})

const creditTone = computed(() => {
  const score = Number(props.currentUser.creditScore || 0)
  if (score < 60) return 'warn'
  if (score < 80) return 'weak'
  return 'good'
})

const txFilterOptions = computed(() => (
  isRunner.value
    ? [
        { label: '全部', value: 'ALL' },
        { label: '结算', value: 'SETTLEMENT' },
        { label: '提现', value: 'WITHDRAW' },
      ]
    : [
        { label: '全部', value: 'ALL' },
        { label: '充值', value: 'RECHARGE' },
        { label: '冻结', value: 'FREEZE' },
        { label: '退款', value: 'REFUND' },
        { label: '支付', value: 'PAY' },
      ]
))

const roleWalletRecords = computed(() => {
  if (!isRunner.value) return props.walletRecords
  return props.walletRecords.filter((row) => ['SETTLEMENT', 'WITHDRAW'].includes(row.type))
})

const filteredWalletRecords = computed(() => {
  if (txFilter.value === 'ALL') return roleWalletRecords.value
  return roleWalletRecords.value.filter((row) => row.type === txFilter.value)
})

watch(
  txFilterOptions,
  (options) => {
    if (!options.some((option) => option.value === txFilter.value)) txFilter.value = 'ALL'
  },
  { immediate: true },
)

function isIncome(type: string) {
  return ['RECHARGE', 'REFUND', 'SETTLEMENT'].includes(type)
}

function amountText(row: WalletTransaction) {
  const sign = isIncome(row.type) ? '+' : '-'
  return `${sign} ${formatMoney(row.amount)}`
}

function txTagType(type: string) {
  const map: Record<string, 'success' | 'warning' | 'danger' | 'info' | 'primary'> = {
    RECHARGE: 'success',
    FREEZE: 'warning',
    REFUND: 'info',
    SETTLEMENT: 'primary',
    WITHDRAW: 'warning',
    PAY: 'danger',
  }
  return map[type] || 'info'
}
</script>

<template>
  <section class="panel wallet-panel">
    <PageHeader :title="pageTitle" :description="pageDescription">
      <template #actions>
        <el-button v-if="isRunner" type="primary" :icon="Money" @click="$emit('withdraw')">申请提现</el-button>
        <el-button v-else type="primary" :icon="Money" @click="$emit('recharge')">钱包充值</el-button>
      </template>
    </PageHeader>

    <div class="wallet-summary-grid">
      <WalletSummaryCard :label="balanceLabel" :value="formatMoney(currentUser.walletBalance)" :hint="balanceHint" tone="good" />
      <WalletSummaryCard v-if="!isRunner" label="冻结金额" :value="formatMoney(currentUser.frozenAmount)" hint="订单完成前暂时冻结" tone="weak" />
      <WalletSummaryCard label="信用分" :value="String(currentUser.creditScore)" :hint="currentUser.creditScore < 60 ? '低于 60 分，请注意履约' : '保持按时履约可稳定提升'" :tone="creditTone" />
      <WalletSummaryCard label="当前角色" :value="roleText" hint="不同角色账单结构会有差异" />
    </div>

    <div class="wallet-credit-meter">
      <span>信用分健康度</span>
      <el-progress
        :percentage="Math.max(0, Math.min(100, Number(currentUser.creditScore || 0)))"
        :status="currentUser.creditScore < 60 ? 'exception' : currentUser.creditScore < 80 ? 'warning' : 'success'"
      />
    </div>

    <el-tabs v-model="activeTab" class="wallet-tabs">
      <el-tab-pane label="钱包流水" name="wallet">
        <div class="wallet-toolbar">
          <el-select v-model="txFilter" style="width: 180px">
            <el-option v-for="item in txFilterOptions" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
        </div>
        <el-table :data="filteredWalletRecords" stripe empty-text="暂无符合条件的钱包流水">
          <el-table-column label="类型" width="110">
            <template #default="{ row }">
              <el-tag :type="txTagType(row.type)" effect="light">{{ txText(row.type) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="金额" width="130">
            <template #default="{ row }">
              <span :class="isIncome(row.type) ? 'tx-plus' : 'tx-minus'">{{ amountText(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column :label="balanceColumnLabel" width="140">
            <template #default="{ row }">{{ formatMoney(row.balanceAfter) }}</template>
          </el-table-column>
          <el-table-column prop="remark" label="说明" min-width="240" />
          <el-table-column label="时间" min-width="180">
            <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>

      <el-tab-pane label="信用分记录" name="credit">
        <el-alert
          title="信用分会根据履约、投诉、评价等行为变化。"
          type="info"
          :closable="false"
          class="wallet-credit-alert"
        />
        <el-table :data="creditLogs" stripe empty-text="暂无信用分变动记录">
          <el-table-column label="变动值" width="110">
            <template #default="{ row }">
              <strong :class="row.changeValue >= 0 ? 'tx-plus' : 'tx-minus'">
                {{ row.changeValue > 0 ? '+' : '' }}{{ row.changeValue }}
              </strong>
            </template>
          </el-table-column>
          <el-table-column prop="scoreAfter" label="变动后分数" width="120" />
          <el-table-column prop="reason" label="原因" min-width="260" />
          <el-table-column label="时间" min-width="180">
            <template #default="{ row }">{{ formatDate(row.createTime) }}</template>
          </el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>
  </section>
</template>
