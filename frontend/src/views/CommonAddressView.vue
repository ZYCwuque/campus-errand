<script setup lang="ts">
/**
 * 常用地址视图：学生维护自己的常用取件点和送达点。
 *
 * 地址的新增、编辑、删除、设为默认都通过父组件调用后端接口；
 * 本组件只负责弹窗表单状态和列表交互。
 */
import { Plus } from '@element-plus/icons-vue'
import { reactive, ref } from 'vue'
import type { CommonAddress } from '../api/types'
import PageHeader from '../components/common/PageHeader.vue'

const props = defineProps<{
  addresses: CommonAddress[]
}>()

const emit = defineEmits<{
  create: [payload: { name: string; address: string; contactName?: string; contactPhone?: string; remark?: string; isDefault?: number }]
  update: [id: number, payload: { name: string; address: string; contactName?: string; contactPhone?: string; remark?: string; isDefault?: number }]
  remove: [id: number]
  setDefault: [id: number]
}>()

const dialogVisible = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({
  name: '',
  address: '',
  contactName: '',
  contactPhone: '',
  remark: '',
  isDefault: 0,
})

function resetForm() {
  editingId.value = null
  form.name = ''
  form.address = ''
  form.contactName = ''
  form.contactPhone = ''
  form.remark = ''
  form.isDefault = 0
}

function openCreate() {
  resetForm()
  dialogVisible.value = true
}

function openEdit(item: CommonAddress) {
  editingId.value = item.id
  form.name = item.name
  form.address = item.address
  form.contactName = item.contactName || ''
  form.contactPhone = item.contactPhone || ''
  form.remark = item.remark || ''
  form.isDefault = item.isDefault || 0
  dialogVisible.value = true
}

function submit() {
  const payload = {
    name: form.name,
    address: form.address,
    contactName: form.contactName || undefined,
    contactPhone: form.contactPhone || undefined,
    remark: form.remark || undefined,
    isDefault: form.isDefault,
  }
  if (editingId.value) {
    emit('update', editingId.value, payload)
  } else {
    emit('create', payload)
  }
  dialogVisible.value = false
}
</script>

<template>
  <section class="panel">
    <PageHeader title="常用地址" description="维护常用取件点和送达点，发布任务时可快速填充。">
      <template #actions>
        <el-button type="primary" :icon="Plus" @click="openCreate">新增地址</el-button>
      </template>
    </PageHeader>

    <el-empty v-if="!addresses.length" description="你还没有常用地址，先新增一条吧。" />
    <div v-else class="order-grid">
      <article v-for="item in addresses" :key="item.id" class="order-card">
        <div class="order-card-head">
          <strong class="order-card-title">{{ item.name }}</strong>
          <el-tag v-if="item.isDefault === 1" type="success">默认</el-tag>
        </div>
        <p class="hint">{{ item.address }}</p>
        <p class="muted">{{ item.contactName || '-' }} · {{ item.contactPhone || '-' }}</p>
        <p class="muted">{{ item.remark || '无备注' }}</p>
        <div class="order-actions">
          <el-button size="small" @click="openEdit(item)">编辑</el-button>
          <el-button v-if="item.isDefault !== 1" size="small" type="success" plain @click="$emit('setDefault', item.id)">设为默认</el-button>
          <el-button size="small" type="danger" plain @click="$emit('remove', item.id)">删除</el-button>
        </div>
      </article>
    </div>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑常用地址' : '新增常用地址'" width="560px">
      <el-form label-position="top">
        <el-form-item label="地址名称"><el-input v-model="form.name" placeholder="例如：南门菜鸟驿站" /></el-form-item>
        <el-form-item label="详细地址"><el-input v-model="form.address" placeholder="例如：学校南门菜鸟驿站 1 号窗口" /></el-form-item>
        <el-form-item label="联系人"><el-input v-model="form.contactName" placeholder="可选" /></el-form-item>
        <el-form-item label="联系电话"><el-input v-model="form.contactPhone" placeholder="可选" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" placeholder="可选，例如取件时间段" /></el-form-item>
        <el-form-item>
          <el-checkbox v-model="form.isDefault" :true-value="1" :false-value="0">设为默认地址</el-checkbox>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </section>
</template>
