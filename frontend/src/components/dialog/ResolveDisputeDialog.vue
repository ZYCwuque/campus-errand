<script setup lang="ts">

const props = defineProps<{
  modelValue: boolean
  responsibility: string
  result: string
}>()

const emit = defineEmits<{
  'update:modelValue': [value: boolean]
  'update:responsibility': [value: string]
  'update:result': [value: string]
  submit: []
}>()

const presets = [
  { label: '投诉成功：跑腿员责任，扣信用分', value: '投诉成功：跑腿员责任，扣信用分', type: 'danger' },
  { label: '投诉不成立：双方继续沟通', value: '投诉不成立：双方继续沟通', type: '' },
  { label: '恶意投诉：信息不实，扣发起人信用分', value: '恶意投诉：信息不实，扣发起人信用分', type: 'warning' },
]

function selectPreset(value: string) {
  emit('update:responsibility', value)
  emit('update:result', value)
}
</script>

<template>
  <el-dialog :model-value="modelValue" title="处理投诉" width="460px" @update:model-value="$emit('update:modelValue', $event)">
    <div class="preset-list">
      <div
        v-for="p in presets"
        :key="p.value"
        class="preset-item"
        :class="{ active: responsibility === p.value, 'is-danger': p.type === 'danger', 'is-warn': p.type === 'warning' }"
        @click="selectPreset(p.value)"
      >
        {{ p.label }}
      </div>
    </div>
    <el-input
      :model-value="result"
      type="textarea"
      :rows="4"
      placeholder="如需补充说明可修改上方内容"
      @update:model-value="$emit('update:result', String($event))"
      style="margin-top:12px"
    />
    <template #footer>
      <el-button @click="$emit('update:modelValue', false)">取消</el-button>
      <el-button type="primary" @click="$emit('submit')">确认处理</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.preset-list { display: flex; flex-direction: column; gap: 8px; }
.preset-item { padding: 12px 16px; border-radius: 8px; background: #f5f5f5; color: #333; font-size: 14px; cursor: pointer; border: 2px solid transparent; }
.preset-item.active { border-color: #409EFF; background: #ecf5ff; color: #409EFF; font-weight: 600; }
.preset-item.is-danger { background: #fef0f0; color: #F56C6C; }
.preset-item.is-danger.active { border-color: #F56C6C; background: #fef0f0; color: #F56C6C; }
.preset-item.is-warn { background: #fdf6ec; color: #E6A23C; }
.preset-item.is-warn.active { border-color: #E6A23C; background: #fdf6ec; color: #E6A23C; }
</style>
