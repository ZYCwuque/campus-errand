<script setup lang="ts">
/**
 * 投诉弹窗：收集投诉原因和可选图片证据。
 *
 * 图片只在前端暂存为 File，真正上传和订单关联由父组件统一完成。
 */
import type { UploadFile, UploadFiles } from 'element-plus'

defineProps<{
  modelValue: boolean
  reason: string
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  'update:reason': [value: string]
  updateProofFiles: [files: File[]]
  submit: []
}>()

// 将 Element Plus 的上传文件列表转换成后端上传接口需要的原始 File 列表。
function onProofChange(_file: UploadFile, files: UploadFiles) {
  const rawFiles = files
    .map((item) => item.raw)
    .filter((item): item is NonNullable<typeof item> => Boolean(item))
    .map((item) => item as File)
  emit('updateProofFiles', rawFiles)
}
</script>

<template>
  <el-dialog :model-value="modelValue" title="发起投诉" width="500px" @update:model-value="emit('update:modelValue', $event)">
    <el-input
      :model-value="reason"
      type="textarea"
      :rows="5"
      placeholder="请说明问题，例如超时未送达、物品损坏、联系不上对方等"
      @update:model-value="emit('update:reason', String($event))"
    />
    <el-upload
      class="mt-12"
      action="#"
      :auto-upload="false"
      :limit="6"
      accept=".jpg,.jpeg,.png,.webp"
      list-type="picture-card"
      @change="onProofChange"
    >
      <span>上传证据</span>
    </el-upload>
    <template #footer>
      <el-button @click="emit('update:modelValue', false)">取消</el-button>
      <el-button type="danger" @click="emit('submit')">提交投诉</el-button>
    </template>
  </el-dialog>
</template>
