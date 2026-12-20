<script setup lang="ts">
/**
 * 登录视图：负责普通账号登录、演示账号快捷进入和注册入口。
 */
import { Box, House, Location, ShoppingBag, User } from '@element-plus/icons-vue'

defineProps<{
  loginMode: 'login' | 'register'
  loginForm: { username: string; password: string }
  registerForm: { username: string; password: string; nickname: string; role: string; phone: string; studentNo: string }
}>()

defineEmits<{
  'update:loginMode': [value: 'login' | 'register']
  login: [username?: string]
  register: []
}>()
</script>

<template>
  <div class="login-page">
    <section class="login-hero" aria-label="校园跑腿代取介绍">
      <div class="brand">
        <div class="brand-mark">CE</div>
        <div>
          <strong>校园跑腿代取</strong>
          <span>Campus Errand</span>
        </div>
      </div>

      <h1>
        <span>校园里的顺路小事，</span>
        <span>交给刚好路过的人</span>
      </h1>
      <p>发布、接单、送达、结算都围绕校园里的真实路线展开，登录后就能进入自己的工作台。</p>

      <div class="login-dispatch-board" aria-label="校园跑腿调度看板">
        <div class="dispatch-headline">
          <span>今日校园委托</span>
          <strong>正在匹配顺路同学</strong>
        </div>

        <div class="login-route-map" aria-hidden="true">
          <div class="route-node">
            <el-icon><House /></el-icon>
            <span>第四食堂</span>
          </div>
          <div class="route-track"><i /></div>
          <div class="route-node is-active">
            <el-icon><ShoppingBag /></el-icon>
            <span>图书馆</span>
          </div>
          <div class="route-track"><i /></div>
          <div class="route-node">
            <el-icon><Location /></el-icon>
            <span>学生宿舍</span>
          </div>
        </div>

        <div class="dispatch-task-stack">
          <article class="dispatch-task-card is-primary">
            <span>快递代取</span>
            <strong>取件后极速配送至学生宿舍</strong>
            <small>待接单 · ￥3.00 · 预计 30 分钟</small>
          </article>
          <article class="dispatch-task-card">
            <span>代买采购</span>
            <strong>买一提抽纸和黑色中性笔，送到图书馆</strong>
            <small>配送中 · 跑腿员已取货</small>
          </article>
        </div>
      </div>

      <div class="login-demo-dock">
        <button type="button" @click="$emit('login', 'student')">
          <el-icon><User /></el-icon>
          <span>学生演示</span>
        </button>
        <button type="button" @click="$emit('login', 'runner2')">
          <el-icon><Location /></el-icon>
          <span>跑腿员演示</span>
        </button>
        <button type="button" @click="$emit('login', 'admin')">
          <el-icon><Box /></el-icon>
          <span>管理员演示</span>
        </button>
      </div>
    </section>

    <section class="login-card">
      <el-tabs :model-value="loginMode" stretch @update:model-value="$emit('update:loginMode', $event as 'login' | 'register')">
        <el-tab-pane label="登录" name="login">
          <el-form label-position="top">
            <el-form-item label="用户名">
              <el-input v-model="loginForm.username" />
            </el-form-item>
            <el-form-item label="密码">
              <el-input v-model="loginForm.password" type="password" show-password />
            </el-form-item>
            <el-button type="primary" size="large" class="full-button" @click="$emit('login')">登录系统</el-button>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="注册" name="register">
          <el-form label-position="top">
            <el-form-item label="用户名">
              <el-input v-model="registerForm.username" />
            </el-form-item>
            <el-form-item label="昵称">
              <el-input v-model="registerForm.nickname" />
            </el-form-item>
            <el-form-item label="密码">
              <el-input v-model="registerForm.password" type="password" show-password />
            </el-form-item>
            <el-form-item label="角色">
              <el-select v-model="registerForm.role">
                <el-option label="学生" value="STUDENT" />
                <el-option label="跑腿员" value="RUNNER" />
              </el-select>
            </el-form-item>
            <el-form-item label="手机号">
              <el-input v-model="registerForm.phone" />
            </el-form-item>
            <el-button type="primary" size="large" class="full-button" @click="$emit('register')">注册并进入</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </section>
  </div>
</template>
