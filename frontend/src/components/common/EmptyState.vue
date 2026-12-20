<script setup lang="ts">
/**
 * 统一空状态组件。
 *
 * 用于替代零散的 el-empty 文案，保证普通用户页面的空状态提示风格一致。
 */
defineProps<{
  description: string
}>()
</script>

<template>
  <el-empty class="wide-empty" :description="description" />
</template>
