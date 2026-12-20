<script setup lang="ts">
/**
 * 个人信息视图：维护昵称、手机号、学号等基础资料。
 *
 * 手机号和学号属于敏感信息，后端返回时会按权限脱敏；
 * 本页只负责编辑当前登录用户自己的资料。
 */
import type { LoginUser } from '../api/types'
import PageHeader from '../components/common/PageHeader.vue'

defineProps<{
  currentUser: LoginUser
  roleLabel: string
  profileForm: { nickname: string; phone: string; studentNo: string }
}>()

defineEmits<{
  submit: []
}>()
</script>

<template>
  <section class="panel">
    <PageHeader title="个人信息" description="完善昵称、手机号和学号，管理员后台可查看这些资料用于身份核对。">
      <template #actions>
        <el-tag>{{ roleLabel }}</el-tag>
      </template>
    </PageHeader>
    <el-form label-position="top" class="profile-form">
      <el-form-item label="用户名">
        <el-input :model-value="currentUser.username" disabled />
      </el-form-item>
      <el-form-item label="昵称">
        <el-input v-model="profileForm.nickname" />
      </el-form-item>
      <el-form-item label="手机号">
        <el-input v-model="profileForm.phone" placeholder="用于订单沟通和管理员核验" />
      </el-form-item>
      <el-form-item label="学号">
        <el-input v-model="profileForm.studentNo" placeholder="校园身份信息，可选" />
      </el-form-item>
      <el-form-item label="信用分">
        <el-input :model-value="currentUser.creditScore" disabled />
      </el-form-item>
      <el-form-item label="账号状态">
        <el-input :model-value="currentUser.status === 'DISABLED' ? '禁用' : '正常'" disabled />
      </el-form-item>
      <el-button type="primary" @click="$emit('submit')">保存个人信息</el-button>
    </el-form>
  </section>
</template>
