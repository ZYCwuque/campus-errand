<script setup lang="ts">
/**
 * 首页和后台通用统计卡片。
 */
defineProps<{
  label: string
  value: string | number
}>()
</script>

<template>
  <div class="summary-card">
    <span>{{ label }}</span>
    <strong>{{ value }}</strong>
  </div>
</template>
