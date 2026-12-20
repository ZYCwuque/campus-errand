<script setup lang="ts">
/**
 * 钱包页顶部概览卡片。
 *
 * tone 用于表达余额、冻结金额、信用分等不同语义，不在页面里重复写样式判断。
 */
defineProps<{
  label: string
  value: string
  hint?: string
  tone?: 'normal' | 'weak' | 'good' | 'warn'
}>()
</script>

<template>
  <div class="wallet-summary-card" :class="`is-${tone || 'normal'}`">
    <span>{{ label }}</span>
    <strong>{{ value }}</strong>
    <small v-if="hint">{{ hint }}</small>
  </div>
</template>
