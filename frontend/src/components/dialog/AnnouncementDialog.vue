<script setup lang="ts">
/**
 * 公告发布弹窗：管理员填写标题和内容后发布到平台公告区。
 */
defineProps<{
  modelValue: boolean
  title: string
  content: string
}>()

defineEmits<{
  'update:modelValue': [value: boolean]
  'update:title': [value: string]
  'update:content': [value: string]
  submit: []
}>()
</script>

<template>
  <el-dialog :model-value="modelValue" title="发布公告" width="460px" @update:model-value="$emit('update:modelValue', $event)">
    <el-form label-position="top">
      <el-form-item label="标题">
        <el-input :model-value="title" @update:model-value="$emit('update:title', String($event))" />
      </el-form-item>
      <el-form-item label="内容">
        <el-input :model-value="content" type="textarea" :rows="5" @update:model-value="$emit('update:content', String($event))" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" @click="$emit('submit')">发布</el-button>
    </template>
  </el-dialog>
</template>
