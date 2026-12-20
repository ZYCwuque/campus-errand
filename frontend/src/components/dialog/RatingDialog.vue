<script setup lang="ts">
/**
 * 评价弹窗：订单完成后由订单相关双方填写评分和评价内容。
 *
 * 弹窗只维护输入状态，信用分恢复等规则由后端评价接口统一执行。
 */
defineProps<{
  modelValue: boolean
  score: number
  content: string
}>()

defineEmits<{
  'update:modelValue': [value: boolean]
  'update:score': [value: number]
  'update:content': [value: string]
  submit: []
}>()
</script>

<template>
  <el-dialog :model-value="modelValue" title="评价本次服务" width="420px" @update:model-value="$emit('update:modelValue', $event)">
    <el-alert class="dialog-tip" type="success" :closable="false" show-icon title="4 星好评可恢复 1 分信用，5 星好评可恢复 2 分信用。" />
    <el-rate :model-value="score" @update:model-value="$emit('update:score', Number($event))" />
    <el-input
      :model-value="content"
      type="textarea"
      :rows="4"
      placeholder="说说本次跑腿体验，例如准时、沟通、物品完好情况"
      @update:model-value="$emit('update:content', String($event))"
    />
    <template #footer>
      <el-button @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" @click="$emit('submit')">提交评价</el-button>
    </template>
  </el-dialog>
</template>
