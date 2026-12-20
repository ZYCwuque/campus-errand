<script setup lang="ts">
/**
 * 跑腿员提现弹窗。
 *
 * 当前项目不接入真实银行卡通道，提现会生成钱包流水并扣减可提现余额。
 */
defineProps<{
  modelValue: boolean
  amount: number
  balance: number
}>()

defineEmits<{
  'update:modelValue': [value: boolean]
  'update:amount': [value: number]
  submit: []
}>()
</script>

<template>
  <el-dialog :model-value="modelValue" title="申请提现" width="380px" @update:model-value="$emit('update:modelValue', $event)">
    <el-form label-position="top">
      <el-form-item label="提现金额">
        <el-input-number
          :model-value="amount"
          :min="1"
          :max="Math.max(1, Number(balance || 0))"
          :precision="2"
          @update:model-value="$emit('update:amount', Number($event || 0))"
        />
      </el-form-item>
      <el-alert :title="`当前可提现 ${Number(balance || 0).toFixed(2)} 元`" type="info" :closable="false" show-icon />
    </el-form>
    <template #footer>
      <el-button @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" @click="$emit('submit')">确认提现</el-button>
    </template>
  </el-dialog>
</template>
