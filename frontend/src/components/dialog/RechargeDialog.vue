<script setup lang="ts">
/**
 * 钱包充值弹窗。
 *
 * 演示环境不接入真实支付，只通过充值接口生成钱包流水并刷新余额。
 */
defineProps<{
  modelValue: boolean
  amount: number
}>()

defineEmits<{
  'update:modelValue': [value: boolean]
  'update:amount': [value: number]
  submit: []
}>()
</script>

<template>
  <el-dialog :model-value="modelValue" title="钱包充值" width="380px" @update:model-value="$emit('update:modelValue', $event)">
    <el-form label-position="top">
      <el-form-item label="充值金额">
        <el-input-number :model-value="amount" :min="1" :precision="2" @update:model-value="$emit('update:amount', Number($event || 0))" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" @click="$emit('submit')">确认充值</el-button>
    </template>
  </el-dialog>
</template>
