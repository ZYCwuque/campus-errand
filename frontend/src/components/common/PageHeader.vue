<script setup lang="ts">
/**
 * 页面统一标题栏。
 *
 * 通过 actions 插槽承载按钮、标签等右侧操作区，保持各页面头部布局一致。
 */
defineProps<{
  title: string
  description?: string
}>()
</script>

<template>
  <div class="panel-head">
    <div>
      <h2>{{ title }}</h2>
      <p v-if="description">{{ description }}</p>
    </div>
    <slot name="actions" />
  </div>
</template>
